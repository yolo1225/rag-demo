// 文件: d:\develop\A14rag\a14rag\src\main\java\com\example\entity\TextChunk.java
package com.example.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TextChunk {
    private String id; // 添加ID字段
    private String content;
    private Map<String, Object> metadata;
    private Integer size;
    private Integer level = 0; // 分块级别，0为顶级，1为子块
    private String parentId; // 父块ID
    private String chunkingStrategy; // 分块策略
    private Integer chunkIndex; // 分块索引
    private Integer startPos; // 起始位置
    private Integer endPos; // 结束位置
}