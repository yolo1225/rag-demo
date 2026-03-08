
package com.example.service;

import com.example.entity.TextChunk;
import com.example.strategy.ChunkingStrategy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ChunkingStrategyService {
    private final Map<String, ChunkingStrategy> strategyMap;
    
    @Autowired
    public ChunkingStrategyService(List<ChunkingStrategy> strategies) {
        this.strategyMap = new HashMap<>();
        for (ChunkingStrategy strategy : strategies) {
            strategyMap.put(strategy.getName(), strategy);
        }
    }
    
    public List<Map<String, String>> getAllStrategies() {
        return strategyMap.values().stream()
                .map(strategy -> {
                    Map<String, String> strategyInfo = new HashMap<>();
                    strategyInfo.put("value", strategy.getName());
                    strategyInfo.put("label", strategy.getLabel());
                    strategyInfo.put("description", strategy.getDescription());
                    return strategyInfo;
                })
                .collect(Collectors.toList());
    }
    
    public ChunkingStrategy getStrategy(String strategyName) {
        return strategyMap.get(strategyName);
    }
    
    public List<TextChunk> executeChunking(String strategyName, String text, int maxChunkSize,int overlap) {
        ChunkingStrategy strategy = getStrategy(strategyName);
        if (strategy == null) {
            throw new IllegalArgumentException("Unknown chunking strategy: " + strategyName);
        }
        return strategy.chunk(text, maxChunkSize,overlap);
    }
}