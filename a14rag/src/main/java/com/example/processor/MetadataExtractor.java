package com.example.processor;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import java.util.HashMap;
import java.util.Map;

@Component
public class MetadataExtractor {
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Map<String, Object> extractFileMetadata(MultipartFile file) {
        Map<String, Object> metadata = new HashMap<>();
        
        // 基本元数据
        metadata.put("fileName", file.getOriginalFilename());
        metadata.put("fileSize", file.getSize());
        metadata.put("contentType", file.getContentType());
        // 添加文件类型信息
        String fileName = file.getOriginalFilename();
        if (fileName != null) {
            if (fileName.toLowerCase().endsWith(".pdf")) {
                metadata.put("fileType", "pdf");
            } else if (fileName.toLowerCase().endsWith(".docx") || fileName.toLowerCase().endsWith(".doc")) {
                metadata.put("fileType", "word");
            } else if (fileName.toLowerCase().endsWith(".txt")) {
                metadata.put("fileType", "text");
            } else if (fileName.toLowerCase().endsWith(".jpg") || fileName.toLowerCase().endsWith(".jpeg")
                    || fileName.toLowerCase().endsWith(".png") || fileName.toLowerCase().endsWith(".gif")) {
                metadata.put("fileType", "image");
            }
        }
        return metadata;
    }

    public Map<String, Object> extractChunkMetadata(String content, int index, int startPos, int endPos,
                                                    String chunkingStrategy, String parentId, int level) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("chunkIndex", index);
        metadata.put("startPosition", startPos);
        metadata.put("endPosition", endPos);
        metadata.put("wordCount", content.split("\\s+").length);
        metadata.put("charCount", content.length());
        metadata.put("chunkingStrategy", chunkingStrategy); // 添加分块策略信息

        if (parentId != null) {
            metadata.put("parentId", parentId); // 添加父块ID
        }

        metadata.put("level", level); // 添加分块级别

        return metadata;
    }
    public String serializeMetadata(Map<String, Object> metadata) {
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception e) {
            throw new RuntimeException("元数据序列化失败", e);
        }
    }
    private void extractPdfMetadata(MultipartFile file, Map<String, Object> metadata) {
        // 使用PDFBox提取PDF元数据
        // 示例：作者、标题、创建日期等
    }
    
    private void extractWordMetadata(MultipartFile file, Map<String, Object> metadata) {
        // 使用Apache POI提取Word元数据
    }
    
    private void extractImageMetadata(MultipartFile file, Map<String, Object> metadata) {
        // 提取图片EXIF信息
    }
}