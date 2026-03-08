package com.example.entity;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class VectorStore {
    // 向量ID
    private String id;
    
    // 分块ID
    private String chunkId;


    private String embedding;

    // 创建时间
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // 获取嵌入向量的List形式
    public List<Float> getEmbeddingList() {
        if (embedding == null) {
            return null;
        }
        // 使用JSON库解析embedding字符串为List<Float>
        // 示例：return new ObjectMapper().readValue(embedding, new TypeReference<List<Float>>() {});
        return null;
    }
    
    // 设置嵌入向量的List形式
    public void setEmbeddingList(List<Float> embeddingList) {
        if (embeddingList == null) {
            this.embedding = null;
            return;
        }
        // 使用JSON库将List<Float>转换为字符串
        // 示例：this.embedding = new ObjectMapper().writeValueAsString(embeddingList);
    }
    
    // 重写toString方法，不包含embedding字段，避免输出过多向量信息
    @Override
    public String toString() {
        return "VectorStore{" +
                "id='" + id + '\'' +
                ", chunkId='" + chunkId + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}