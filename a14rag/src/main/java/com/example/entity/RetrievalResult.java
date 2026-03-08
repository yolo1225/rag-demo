package com.example.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RetrievalResult {
    // 分块ID
    private String chunkId;
    
    // 文件ID
    private String fileId;
    
    // 分块内容
    private String content;
    
    // 相似度
    private float similarity;
    
    // 元数据
    private String metadata;

    // 重写toString方法，不包含content字段，避免输出过多的分块内容
    @Override
    public String toString() {
        return "RetrievalResult{" +
                "chunkId='" + chunkId + '\'' +
                ", fileId='" + fileId + '\'' +
                ", similarity=" + similarity +
                ", metadata='" + metadata + '\'' +
                '}';
    }
}