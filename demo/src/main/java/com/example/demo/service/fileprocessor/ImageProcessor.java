package com.example.demo.service.fileprocessor;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.repository.DocumentVectorRepository;
import com.example.demo.service.EmbeddingService;
import com.example.demo.service.OcrService;
import com.example.demo.util.ImageSizeUtil;
import com.example.demo.util.SplitterUtil;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ImageProcessor {

    private final EmbeddingService embeddingService;
    private final OcrService ocrService;
    private final DocumentVectorRepository documentVectorRepository;

    public ImageProcessor(EmbeddingService embeddingService, OcrService ocrService, DocumentVectorRepository documentVectorRepository) {
        this.embeddingService = embeddingService;
        this.ocrService = ocrService;
        this.documentVectorRepository = documentVectorRepository;
    }

    // public void processImage(MultipartFile imageFile) throws IOException, InterruptedException {
    //     try {
    //             byte[] imageBytes = imageFile.getBytes();
    //             imageBytes = ImageSizeUtil.resizeImage(imageBytes);
    //             String ocrText = ocrService.ocrImageToText(imageBytes);
    //             if (ocrText != null && !ocrText.isBlank()) {
    //                 List<String> chunks = SplitterUtil.split(ocrText);
    //                 for (int j = 0; j < chunks.size(); j++) {
    //                     saveVectorChunk(file, chunks.get(j), j);
    //                 }

    //             }
    //         } catch (IOException e) {
    //             System.err.println("为图片文件生成向量/OCR时出错: " + e.getMessage());
    //         } catch (Exception e) {
    //             System.err.println("为图片文件生成向量/OCR时错误: " + e.getMessage());
    //         }
    // }
}
