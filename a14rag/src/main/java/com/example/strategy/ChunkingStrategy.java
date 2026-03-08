package com.example.strategy;

import com.example.entity.TextChunk;

import java.util.List;

public interface ChunkingStrategy {
    String getName();
    String getLabel();
    String getDescription();
    List<TextChunk> chunk(String text, int maxChunkSize,int overlap);
}
