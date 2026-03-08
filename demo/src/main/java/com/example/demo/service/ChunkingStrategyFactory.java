package com.example.demo.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.example.demo.entity.ChunkingMethod;
import com.example.demo.service.chunking.ChunkingStrategy;

/**
 * 分块策略工厂
 * 负责管理和创建不同的分块策略实例
 */
@Component
public class ChunkingStrategyFactory {
    
    private final Map<ChunkingMethod, ChunkingStrategy> strategies = new ConcurrentHashMap<>();
    
    @Autowired
    public ChunkingStrategyFactory(Map<String, ChunkingStrategy> strategyBeans) {
        // 自动注入所有实现了ChunkingStrategy接口的Bean
        for (Map.Entry<String, ChunkingStrategy> entry : strategyBeans.entrySet()) {
            ChunkingStrategy strategy = entry.getValue();
            String strategyName = strategy.getStrategyName();
            
            // 根据策略名称映射到对应的枚举值
            try {
                ChunkingMethod method = ChunkingMethod.valueOf(strategyName);
                strategies.put(method, strategy);
                System.out.println("注册分块策略: " + method.getCode() + " -> " + strategy.getClass().getSimpleName());
            } catch (IllegalArgumentException e) {
                System.err.println("未识别的策略名称: " + strategyName + ", 类名: " + strategy.getClass().getSimpleName());
            }
        }
    }
    
    /**
     * 根据分块方法获取对应的策略
     * @param method 分块方法
     * @return 对应的分块策略
     * @throws RuntimeException 如果找不到对应的策略
     */
    public ChunkingStrategy getStrategy(ChunkingMethod method) {
        ChunkingStrategy strategy = strategies.get(method);
        if (strategy == null) {
            throw new RuntimeException("未找到对应的分块策略: " + method.getCode());
        }
        return strategy;
    }
    
    /**
     * 根据策略名称获取策略
     * @param strategyName 策略名称
     * @return 对应的分块策略
     */
    public ChunkingStrategy getStrategy(String strategyName) {
        ChunkingMethod method = ChunkingMethod.fromString(strategyName);
        return getStrategy(method);
    }
    
    /**
     * 获取所有可用的策略
     * @return 策略映射
     */
    public Map<ChunkingMethod, ChunkingStrategy> getAllStrategies() {
        return new ConcurrentHashMap<>(strategies);
    }
    
    /**
     * 检查策略是否可用
     * @param method 分块方法
     * @return 是否可用
     */
    public boolean isStrategyAvailable(ChunkingMethod method) {
        return strategies.containsKey(method);
    }
}