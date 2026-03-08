package com.example.strategy.impl;

import com.example.entity.TextChunk;
import com.example.strategy.ChunkingStrategy;
import com.example.utils.SplitterUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;


@Slf4j
@Component("RECURSIVE")
public class RecursiveChunkingStrategy implements ChunkingStrategy {
    @Override
    public String getName() {
        return "RECURSIVE";
    }
    
    @Override
    public String getLabel() {
        return "递归字符分块";
    }
    
    @Override
    public String getDescription() {
        return "按字符长度递归分割文本，不断裂语义，适合大多数文档";
    }
    
    @Override
    public List<TextChunk> chunk(String text, int maxChunkSize,int overlap) {
        List<TextChunk> chunks = new ArrayList<>();
        if (text.length() <= maxChunkSize) {
            TextChunk chunk = new TextChunk();
            chunk.setContent(text);
            chunks.add(chunk);
            return chunks;
        }
        
        // 递归分块
        List<String> Chunks = SplitterUtils.split(text, maxChunkSize, overlap);
        for (int i = 0; i < Chunks.size(); i++) {
            String chunkText = Chunks.get(i);
            if (chunkText.trim().isEmpty()) {
                continue;
            }
            try {
                TextChunk chunk = new TextChunk();
                chunk.setContent(chunkText);
                chunks.add(chunk);
            } catch (Exception e) {
                log.info("警告：无法为文本块生成向量: {}", e.getMessage());
            }
        }
        return chunks;
    }
}