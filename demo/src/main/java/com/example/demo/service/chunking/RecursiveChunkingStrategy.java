package com.example.demo.service.chunking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.service.EmbeddingService;
import com.example.demo.util.SplitterUtil;
import com.example.demo.util.VectorUtil;

/**
 * 递归字符分块策略（默认策略）
 */
@Component
public class RecursiveChunkingStrategy implements ChunkingStrategy {
    
    @Autowired
    private EmbeddingService embeddingService;
    
    @Value("${chunking.recursive.size:512}")
    private int chunkSize;
    
    @Value("${chunking.recursive.overlap:0}")
    private int chunkOverlap;

    @Override
    public List<DocumentVector> chunk(File file, String content) {
        List<DocumentVector> result = new ArrayList<>();
        
        try {
            // 使用SplitterUtil进行递归字符分块
            List<String> chunks = SplitterUtil.split(content, chunkSize, chunkOverlap);
            
            for (int i = 0; i < chunks.size(); i++) {
                String chunkText = chunks.get(i);
                if (chunkText.trim().isEmpty()) {
                    continue;
                }
                
                try {
                    DocumentVector vector = createDocumentVector(file, chunkText, i);
                    result.add(vector);
                } catch (Exception e) {
                    System.err.println("警告：无法为文本块生成向量: " + e.getMessage());
                }
            }
            
            System.out.println("递归分块完成: " + file.getFileName() 
                + ", 块数量: " + result.size() 
                + ", 块大小: " + chunkSize 
                + ", 重叠: " + chunkOverlap);
                
        } catch (Exception e) {
            System.err.println("递归分块失败: " + e.getMessage());
            throw new RuntimeException("递归分块失败", e);
        }
        
        return result;
    }
    
    private DocumentVector createDocumentVector(File file, String content, int chunkIndex) {
        float[] embedding = embeddingService.generateEmbedding(content);
        
        DocumentVector vector = new DocumentVector();
        vector.setContent(content);
        vector.setFile(file);
        vector.setKnowledgeBase(file.getKnowledgeBase());
        vector.setEmbedding(embedding);
        vector.setCreatedAt(LocalDateTime.now());
        
        // 设置分块信息
        vector.setChunkType("recursive");
        vector.setChunkLevel(2);
        vector.setPositionStart(0); // 将在后续版本中计算
        vector.setPositionEnd(content.length());
        
        // 构建元数据
        Map<String, Object> metadata = VectorUtil.buildMetadata(file, content, chunkIndex, "recursive");
        vector.setMetadata(metadata);
        
        return vector;
    }
    

    @Override
    public String getStrategyName() {
        return "RECURSIVE";
    }

    @Override
    public String getStrategyDescription() {
        return "递归字符分块";
    }
}