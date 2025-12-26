package com.example.demo.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import com.example.demo.entity.File;

public class VectorUtil {
    /**
     * 将 float[] 转为逗号分隔字符串（不含空格、不含中括号）
     */
    public static String convertFloatArrayToString(float[] arr) {
        if (arr == null || arr.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < arr.length; i++) {
            sb.append(arr[i]);
            if (i < arr.length - 1) {
                sb.append(',');
            }
        }
        sb.append(']');
        return sb.toString();
    }

    /**
     * 将字符串转换为float数组
     */
    public static float[] convertStringToFloatArray(String str) {
        String[] parts = str.split(",");
        float[] arr = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            arr[i] = Float.parseFloat(parts[i].trim());
        }
        return arr;
    }

    /**
     * 计算余弦相似度
     */
    public static float calculateCosineSimilarity(float[] vectorA, float[] vectorB) {
        if (vectorA.length != vectorB.length) {
            return 0.0f;
        }
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < vectorA.length; i++) {
            dotProduct += vectorA[i] * vectorB[i];
            normA += Math.pow(vectorA[i], 2);
            normB += Math.pow(vectorB[i], 2);
        }
        if (normA == 0.0 || normB == 0.0) {
            return 0.0f;
        }
        return (float) (dotProduct / (Math.sqrt(normA) * Math.sqrt(normB)));
    }
    
    /**
     * 构造元数据
     * 过滤检索文档
     * 用于上下文（未实现）
     */
    public static Map<String, Object> buildMetadata(File file, String content, int chunkIndex, String chunkType) {
        Map<String, Object> metadata = new HashMap<>();
        
        // 基本信息
        metadata.put("chunk_stragy", chunkType);
        metadata.put("chunk_index", chunkIndex);
        metadata.put("content_length", content.length());
        metadata.put("source_file", file.getFileName());
        
        // 文档类型特定信息
        String fileName = file.getFileName().toLowerCase();
        if (fileName.endsWith(".pdf")) {
            metadata.put("doc_type", "pdf");
        } else if (fileName.endsWith(".docx") || fileName.endsWith(".doc")) {
            metadata.put("doc_type", "word");
        } else if (fileName.endsWith(".txt")) {
            metadata.put("doc_type", "text");
        } else if (fileName.endsWith(".xlsx") || fileName.endsWith(".xls")) {
            metadata.put("doc_type", "excel");
        }
        
        return metadata;
    }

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
            System.err.println("从PDF提取图像时出错: " + e.getMessage());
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
            System.err.println("从DOCX提取图像时出错: " + e.getMessage());
        }
        return images;
    }

    public static String extractText(MultipartFile file) throws IOException {
        String fileName = file.getOriginalFilename();
        if (fileName == null) {
            return "未知文件";
        }

        try {
            // 使用Apache Tika自动检测文件类型并提取内容
            org.apache.tika.Tika tika = new org.apache.tika.Tika();
            String content = tika.parseToString(file.getInputStream());

            // 如果内容为空，返回文件名和类型信息
            if (content == null || content.trim().isEmpty()) {
                content = "文件名: " + fileName + "\n类型: " + file.getContentType();
            }

            return content;
        } catch (Exception e) {
            e.printStackTrace();
            // 如果提取失败，返回文件名，避免整个上传过程失败
            return "文件名: " + fileName;
        }
    }
}
