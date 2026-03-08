package com.example.strategy.impl;

import com.example.entity.TextChunk;
import com.example.strategy.ChunkingStrategy;
import com.example.utils.SplitterUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
@Slf4j
@Component("PARENT_CHILD")
public class ParentChildChunkingStrategy implements ChunkingStrategy {
    @Override
    public String getName() {
        return "PARENT_CHILD";
    }
    
    @Override
    public String getLabel() {
        return "父子模式分块";
    }
    
    @Override
    public String getDescription() {
        return "保留父节点上下文的分块方式，适合结构化文档";
    }
    
    @Override
    public List<TextChunk> chunk(String text, int maxChunkSize, int overlap) {
        List<TextChunk> chunks = new ArrayList<>();
        // 1. 先分成大块（父块）
        List<TextChunk> parentChunks = splitIntoParentChunks(text, maxChunkSize * 3,overlap);
        // 2. 对每个大块分成小块（子块）
        for (TextChunk parentChunk : parentChunks) {
            List<TextChunk> childChunks = splitIntoChildChunks(parentChunk.getContent(), maxChunkSize, overlap);

            // 3. 设置父子关系
            for (TextChunk childChunk : childChunks) {
                childChunk.setParentId(parentChunk.getId());
                childChunk.setLevel(1);
                chunks.add(childChunk);
            }

            // 4. 也添加父块，用于提供上下文
            parentChunk.setLevel(0);
            chunks.add(parentChunk);
        }
        return chunks;
    }
    private List<TextChunk> splitIntoParentChunks(String text, int maxParentSize,int overlap) {
        List<TextChunk> chunks = new ArrayList<>();
        List<String> parents = SplitterUtils.split(text, maxParentSize, overlap);
        for(int i = 0; i < parents.size();i ++){
            String parentText = parents.get(i);

            if (parentText.trim().isEmpty()) {
                continue;
            }
            try {
                TextChunk chunk = new TextChunk();
                chunk.setId(java.util.UUID.randomUUID().toString());
                chunk.setContent(parentText);
                chunks.add(chunk);
            } catch (Exception e) {
                log.info("警告：无法分成父块: {}", e.getMessage());
            }
        }
        return chunks;
    }
    private List<TextChunk> splitIntoChildChunks(String text, int maxChildSize, int overlap) {
        List<TextChunk> chunks = new ArrayList<>();
        List<String> parents = SplitterUtils.split(text, maxChildSize, overlap);
        for(int i = 0; i < parents.size();i ++){
            String parentText = parents.get(i);

            if (parentText.trim().isEmpty()) {
                continue;
            }
            try {
                TextChunk chunk = new TextChunk();
                chunk.setId(java.util.UUID.randomUUID().toString());
                chunk.setContent(parentText);
                chunks.add(chunk);
            } catch (Exception e) {
                log.info("警告：无法分成子块: {}", e.getMessage());
            }
        }
        return chunks;
    }
}