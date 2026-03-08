package com.example.processor;

import com.example.entity.FileContent;
import com.example.entity.ImageContent;
import com.example.utils.VectorUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class FileTypeProcessor {
    @Autowired
    private ImageProcessor imageProcessor;
    public FileContent processFile(MultipartFile file) {

        FileContent fileContent = new FileContent();
        String fileName = Objects.requireNonNull(file.getOriginalFilename()).toLowerCase();
        // 根据文件类型处理
        if (fileName.endsWith(".pdf")) {
            processPdf(file, fileContent);
        } else if (fileName.endsWith(".docx") || fileName.endsWith(".doc")) {
            processWord(file, fileContent);
        } else if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")
                || fileName.endsWith(".png") || fileName.endsWith(".gif")) {
            processImage(file, fileContent);
        } else {
            // 通用处理
            String content = VectorUtils.extractText(file);
            fileContent.setTextContent(content);
        }

        return fileContent;
    }

    private void processPdf(MultipartFile file, FileContent fileContent) {
        // 提取文本
        String textContent = VectorUtils.extractText(file);
        fileContent.setTextContent(textContent);

        // 提取图片
        try {
            List<byte[]> images = VectorUtils.extractImagesFromPdf(file.getBytes());
            if (!images.isEmpty()) {
                // 处理图片（如OCR）
                List<ImageContent> imageContents = new ArrayList<>();
                ExecutorService executorService = Executors.newFixedThreadPool(Math.min(images.size(), 5));
                List<Future<ImageContent>> futures = new ArrayList<>();
                for (byte[] imageData : images) {
                    futures.add(executorService.submit(() -> {
                        try {
                            return imageProcessor.process(imageData);
                        } catch (Exception e) {
                            log.error("处理图片时出错: {}", e.getMessage());
                            return null;
                        }
                    }));
                }
                for (Future<ImageContent> future : futures) {
                    try {
                        ImageContent imageContent = future.get(30, TimeUnit.SECONDS); // 添加超时
                        if (imageContent != null) {
                            imageContents.add(imageContent);
                        }
                    } catch (Exception e) {
                        log.error("获取图片处理结果时出错: {}", e.getMessage());
                    }
                }
                executorService.shutdown();
                fileContent.setImageContents(imageContents);
            }
        } catch (Exception e) {
            System.err.println("提取PDF图片时出错: " + e.getMessage());
        }
    }
    private void processWord(MultipartFile file,FileContent fileContent) {
        // 提取文本
        String textContent = VectorUtils.extractText(file);
        fileContent.setTextContent(textContent);

        // 提取图片
        try {
            List<byte[]> images = VectorUtils.extractImagesFromDocx(file.getBytes());
            if (!images.isEmpty()) {
                // 处理图片（如OCR）
                List<ImageContent> imageContents = new ArrayList<>();
                for (byte[] imageData : images) {
                    try {
                        ImageContent imageContent = imageProcessor.process(imageData);
                        imageContents.add(imageContent);
                    } catch (Exception e) {
                        System.err.println("处理图片时出错: " + e.getMessage());
                    }
                }
                fileContent.setImageContents(imageContents);
            }
        } catch (Exception e) {
            System.err.println("提取Word图片时出错: " + e.getMessage());
        }
    }

    private void processImage(MultipartFile file, FileContent fileContent) {
        try {
            byte[] imageData = file.getBytes();

            // 处理图片（如OCR）
            List<ImageContent> imageContents = new ArrayList<>();

            ImageContent imageContent = imageProcessor.process(imageData);
            imageContents.add(imageContent);

            fileContent.setImageContents(imageContents);
            // 将OCR文本添加到主文本中
            if (imageContent.getOcrText() != null && !imageContent.getOcrText().isEmpty()) {
                fileContent.setTextContent(imageContent.getOcrText());
            }
        } catch (Exception e) {
            System.err.println("处理图片时出错: " + e.getMessage());
            // 如果处理失败，返回文件名
            fileContent.setTextContent("文件名: " + file.getOriginalFilename());
        }
    }
}