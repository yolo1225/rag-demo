package com.example.utils;

import com.example.entity.File;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class VectorUtils {
    /**
     * 从PDF文件中提取图像
     */
    public static List<byte[]> extractImagesFromPdf(byte[] pdfBytes) {
        List<byte[]> images = new ArrayList<>();
        try (PDDocument document = PDDocument.load(pdfBytes)) {
            for (PDPage page : document.getPages()) {
                PDResources resources = page.getResources();
                for (COSName name : resources.getXObjectNames()) {
                    PDXObject xObject = resources.getXObject(name);
                    if (xObject instanceof PDImageXObject) {
                        PDImageXObject image = (PDImageXObject) xObject;
                        BufferedImage bufferedImage = image.getImage();
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        ImageIO.write(bufferedImage, "png", baos);
                        images.add(baos.toByteArray());
                    }
                }
            }
        } catch (Exception e) {
            log.info("从PDF提取图像时出错: {}" , e.getMessage());
        }
        return images;
    }

    /**
     * 从DOCX文件中提取图像
     */
    public static List<byte[]> extractImagesFromDocx(byte[] docxBytes) {
        List<byte[]> images = new ArrayList<>();
        try (ByteArrayInputStream bais = new ByteArrayInputStream(docxBytes); XWPFDocument document = new XWPFDocument(bais)) {

            List<XWPFPictureData> pictures = document.getAllPictures();
            for (XWPFPictureData picture : pictures) {
                images.add(picture.getData());
            }
        } catch (Exception e) {
            log.info("从DOCX提取图像时出错: {}" , e.getMessage());
        }
        return images;
    }

    public static String extractText(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        if (fileName == null) {
            return "未知文件";
        }

        // 第一级：尝试使用完全绕过字体解析的方法（流式处理）
        try {
            return extractTextWithoutFontProcessing(file, fileName);
        } catch (Exception e) {
            log.warn("无字体处理提取失败: {}", e.getMessage());
        }

        // 第二级：尝试使用基本Tika解析（流式处理）
        try {
            // 优化 PDFBox 字体处理配置
            optimizeFontHandling();

            // 使用基本Tika解析，避免复杂的字体处理
            org.apache.tika.Tika tika = new org.apache.tika.Tika();
            // 使用输入流直接处理，避免一次性加载整个文件
            try (java.io.InputStream inputStream = file.getInputStream()) {
                String content = tika.parseToString(inputStream);

                if (content == null || content.trim().isEmpty()) {
                    content = "文件名: " + fileName + "\n类型: " + file.getContentType();
                }

                return content;
            }
        } catch (Exception e) {
            // 详细记录异常类型
            log.warn("Tika提取文本时出错: {}", e.getMessage(), e);

            // 第三级：针对不同类型的异常采取不同的处理策略
            if (isFontRelatedException(e)) {
                // 字体相关异常，尝试使用PDFBox的备用字体处理
                try {
                    return handleFontException(file, fileName);
                } catch (Exception ex) {
                    log.warn("字体异常处理失败: {}", ex.getMessage());
                }
            }

            // 第四级：尝试基本读取
            try {
                return handleEOFException(file, fileName);
            } catch (Exception ex) {
                log.warn("基本读取失败: {}", ex.getMessage());
            }

            // 最终降级：返回文件名
            return "文件名: " + fileName;
        }
    }

    /**
     * 检查是否为字体相关异常
     */
    private static boolean isFontRelatedException(Throwable e) {
        if (e == null) return false;

        // 检查异常消息
        String message = e.getMessage();
        if (message != null && (
                message.contains("font") || message.contains("Font") ||
                        message.contains("TTF") || message.contains("ttf") ||
                        message.contains("EOFException")
        )) {
            return true;
        }

        // 检查异常类型
        String className = e.getClass().getName();
        if (className.contains("Font") || className.contains("font") ||
                className.contains("EOFException")) {
            return true;
        }

        // 检查堆栈跟踪
        StackTraceElement[] stackTrace = e.getStackTrace();
        for (StackTraceElement element : stackTrace) {
            if (element.getClassName().contains("fontbox") ||
                    element.getClassName().contains("FontBox") ||
                    element.getMethodName().contains("font") ||
                    element.getMethodName().contains("Font")) {
                return true;
            }
        }

        // 检查 cause
        return isFontRelatedException(e.getCause());
    }

    /**
     * 完全绕过字体处理的文本提取方法
     */
    private static String extractTextWithoutFontProcessing(MultipartFile file, String fileName) throws Exception {
        String extension = fileName != null && fileName.contains(".")
                ? fileName.substring(fileName.lastIndexOf(".")).toLowerCase()
                : "";

        if (".pdf".equals(extension)) {
            return extractPdfTextWithoutFonts(file);
        } else if (".docx".equals(extension) || ".doc".equals(extension)) {
            return extractWordTextWithoutFonts(file);
        } else if (".txt".equals(extension)) {
            return extractPlainText(file);
        } else {
            // 其他文件类型，尝试基本读取
            return handleEOFException(file, fileName);
        }
    }

    /**
     * 提取PDF文本，完全绕过字体处理（流式处理）
     */
    private static String extractPdfTextWithoutFonts(MultipartFile file) throws Exception {
        // 禁用字体缓存和相关功能
        System.setProperty("org.apache.pdfbox.fontcache", "false");
        System.setProperty("org.apache.pdfbox.metadata", "false");

        try (java.io.InputStream inputStream = file.getInputStream();
             org.apache.pdfbox.pdmodel.PDDocument document = org.apache.pdfbox.pdmodel.PDDocument.load(inputStream)) {
            // 创建一个自定义的PDFTextStripper，覆盖字体处理方法
            org.apache.pdfbox.text.PDFTextStripper stripper = new org.apache.pdfbox.text.PDFTextStripper() {
                @Override
                protected void processTextPosition(org.apache.pdfbox.text.TextPosition text) {
                    try {
                        super.processTextPosition(text);
                    } catch (Exception e) {
                        // 忽略字体处理异常
                    }
                }
            };

            // 设置批量处理大小，提高大文件处理效率
            stripper.setStartPage(1);
            stripper.setEndPage(document.getNumberOfPages());
            stripper.setSortByPosition(true);

            // 使用StringBuilder累积文本，避免字符串拼接开销
            StringBuilder content = new StringBuilder();

            // 逐页处理，减少内存占用
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                content.append(stripper.getText(document));
                content.append("\n");
            }

            return content.toString();
        } finally {
            // 清理系统属性
            System.clearProperty("org.apache.pdfbox.fontcache");
            System.clearProperty("org.apache.pdfbox.metadata");
        }
    }

    /**
     * 提取Word文本，避免复杂字体处理（流式处理）
     */
    private static String extractWordTextWithoutFonts(MultipartFile file) throws Exception {
        try (java.io.InputStream inputStream = file.getInputStream()) {
            if (file.getOriginalFilename() != null && file.getOriginalFilename().toLowerCase().endsWith(".docx")) {
                // 流式处理DOCX文件
                org.apache.poi.xwpf.usermodel.XWPFDocument doc = new org.apache.poi.xwpf.usermodel.XWPFDocument(inputStream);
                org.apache.poi.xwpf.extractor.XWPFWordExtractor extractor = new org.apache.poi.xwpf.extractor.XWPFWordExtractor(doc);
                return extractor.getText();
            } else {
                // 流式处理DOC文件
                org.apache.poi.hwpf.HWPFDocument doc = new org.apache.poi.hwpf.HWPFDocument(inputStream);
                org.apache.poi.hwpf.extractor.WordExtractor extractor = new org.apache.poi.hwpf.extractor.WordExtractor(doc);
                return extractor.getText();
            }
        }
    }

    /**
     * 提取纯文本文件（流式处理）
     */
    private static String extractPlainText(MultipartFile file) throws Exception {
        try (java.io.InputStream inputStream = file.getInputStream();
             java.io.BufferedReader reader = new java.io.BufferedReader(
                     new java.io.InputStreamReader(inputStream, "UTF-8"), 8192)) { // 使用8KB缓冲区
            StringBuilder content = new StringBuilder(1024 * 1024); // 预分配1MB容量
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
                // 定期清理内存，避免 StringBuilder 过大
                if (content.length() > 50 * 1024 * 1024) { // 超过50MB时
                    log.info("文本内容已超过50MB，继续处理...");
                }
            }
            return content.toString();
        }
    }

    /**
     * 优化字体处理配置
     */
    private static void optimizeFontHandling() {
        // PDFBox 字体处理优化
        System.setProperty("sun.java2d.cmm", "sun.java2d.cmm.kcms.KcmsServiceProvider");
        System.setProperty("org.apache.pdfbox.rendering.FontMapperImpl", "org.apache.pdfbox.pdmodel.font.FontMapperImpl");
        System.setProperty("org.apache.pdfbox.metadata", "false");
        System.setProperty("org.apache.pdfbox.contentstream", "false");

        // 禁用字体缓存以避免内存问题
        System.setProperty("org.apache.pdfbox.fontcache", "false");

        // 设置字体替换策略
        System.setProperty("org.apache.pdfbox.font.substitution", "true");
    }

    /**
     * 处理字体相关异常
     */
    private static String handleFontException(MultipartFile file, String fileName) {
        log.info("处理字体异常，尝试使用备用字体处理策略");

        try {
            // 尝试使用PDFBox直接提取文本，绕过复杂的字体解析
            String extension = fileName != null && fileName.contains(".")
                    ? fileName.substring(fileName.lastIndexOf(".")).toLowerCase()
                    : "";

            if (".pdf".equals(extension)) {
                return extractTextFromPdf(file);
            } else if (".docx".equals(extension) || ".doc".equals(extension)) {
                return extractTextFromWord(file);
            } else {
                // 其他文件类型，尝试基本读取
                return handleEOFException(file, fileName);
            }
        } catch (Exception ex) {
            log.warn("备用字体处理策略失败: {}", ex.getMessage());
            return "文件名: " + fileName;
        }
    }

    /**
     * 处理文件结束异常
     */
    private static String handleEOFException(MultipartFile file, String fileName) {
        log.info("处理文件结束异常，尝试基本读取");

        try {
            // 使用简单的文件读取方式提取文本
            byte[] bytes = file.getBytes();
            // 尝试多种编码
            try {
                return new String(bytes, "UTF-8");
            } catch (Exception e) {
                try {
                    return new String(bytes, "GBK");
                } catch (Exception ex) {
                    return new String(bytes);
                }
            }
        } catch (Exception ex) {
            log.warn("基本读取失败: {}", ex.getMessage());
            return "文件名: " + fileName;
        }
    }

    /**
     * 从PDF文件提取文本，使用更宽松的字体处理（流式处理）
     */
    private static String extractTextFromPdf(MultipartFile file) throws Exception {
        try (java.io.InputStream inputStream = file.getInputStream();
             org.apache.pdfbox.pdmodel.PDDocument document = org.apache.pdfbox.pdmodel.PDDocument.load(inputStream)) {
            org.apache.pdfbox.text.PDFTextStripper stripper = new org.apache.pdfbox.text.PDFTextStripper();
            // 设置更宽松的文本提取参数
            stripper.setSortByPosition(true);
            stripper.setShouldSeparateByBeads(false);

            // 逐页处理，减少内存占用
            StringBuilder content = new StringBuilder();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                content.append(stripper.getText(document));
                content.append("\n");
            }

            return content.toString();
        }
    }

    /**
     * 从Word文件提取文本（流式处理）
     */
    private static String extractTextFromWord(MultipartFile file) throws Exception {
        try (java.io.InputStream inputStream = file.getInputStream()) {
            if (file.getOriginalFilename() != null && file.getOriginalFilename().toLowerCase().endsWith(".docx")) {
                // 流式处理DOCX文件
                org.apache.poi.xwpf.usermodel.XWPFDocument doc = new org.apache.poi.xwpf.usermodel.XWPFDocument(inputStream);
                org.apache.poi.xwpf.extractor.XWPFWordExtractor extractor = new org.apache.poi.xwpf.extractor.XWPFWordExtractor(doc);
                return extractor.getText();
            } else {
                // 流式处理DOC文件
                org.apache.poi.hwpf.HWPFDocument doc = new org.apache.poi.hwpf.HWPFDocument(inputStream);
                org.apache.poi.hwpf.extractor.WordExtractor extractor = new org.apache.poi.hwpf.extractor.WordExtractor(doc);
                return extractor.getText();
            }
        }
    }
}