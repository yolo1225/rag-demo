package com.example.entity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.Map;
@Slf4j
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FileChunk {
    // 分块ID
    private String id;
    
    // 文件ID
    private String fileId;
    
    // 分块索引
    private Integer chunkIndex;
    
    // 分块内容
    private String content;
    
    // 元数据（JSON格式）
    private String metadata;
    
    // 创建时间
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // 获取元数据的Map形式
    public Map<String, Object> getMetadataMap() {
        if (metadata == null) {
            return null;
        }
        try {
            return new ObjectMapper().readValue(metadata, new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            log.error("解析元数据失败: {}", e.getMessage());
            return null;
        }
    }
    
    // 设置元数据的Map形式
    public void setMetadataMap(Map<String, Object> metadataMap) {
        if (metadataMap == null) {
            this.metadata = null;
            return;
        }
        try {
            this.metadata = new ObjectMapper().writeValueAsString(metadataMap);
        } catch (JsonProcessingException e) {
            log.error("序列化元数据失败: {}", e.getMessage());
        }
    }
}