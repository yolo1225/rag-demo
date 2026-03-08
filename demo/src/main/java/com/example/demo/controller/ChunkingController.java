package com.example.demo.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.entity.ChunkingMethod;
import com.example.demo.service.ChunkingStrategyFactory;
import com.example.demo.service.chunking.ChunkingStrategy;
import org.springframework.web.bind.annotation.PathVariable;
/**
 * 分块策略控制器
 * 提供分块策略相关的API接口
 */
@RestController
@RequestMapping("/api/chunking")
public class ChunkingController {
    
    @Autowired
    private ChunkingStrategyFactory chunkingStrategyFactory;
    
    /**
     * 获取所有可用的分块策略
     * @return 分块策略列表
     */
    @GetMapping("/strategies")
    public ResponseEntity<List<Map<String, Object>>> getAvailableStrategies() {
        List<Map<String, Object>> strategies = new ArrayList<>();
        
        // 获取所有策略
        Map<ChunkingMethod, ChunkingStrategy> allStrategies = chunkingStrategyFactory.getAllStrategies();
        
        for (ChunkingMethod method : ChunkingMethod.values()) {
            Map<String, Object> strategyInfo = new HashMap<>();
            strategyInfo.put("code", method.getCode());
            strategyInfo.put("description", method.getDescription());
            strategyInfo.put("available", allStrategies.containsKey(method));
            
            if (allStrategies.containsKey(method)) {
                ChunkingStrategy strategy = allStrategies.get(method);
                strategyInfo.put("strategyName", strategy.getStrategyName());
                strategyInfo.put("strategyDescription", strategy.getStrategyDescription());
            }
            
            strategies.add(strategyInfo);
        }
        
        return ResponseEntity.ok(strategies);
    }
    
    /**
     * 获取指定策略的详细信息
     * @param strategyCode 策略代码
     * @return 策略详细信息
     */
    @GetMapping("/strategies/{strategyCode}")
    public ResponseEntity<Map<String, Object>> getStrategyInfo(@PathVariable String strategyCode) {
        try {
            ChunkingMethod method = ChunkingMethod.fromString(strategyCode);
            ChunkingStrategy strategy = chunkingStrategyFactory.getStrategy(method);
            
            Map<String, Object> strategyInfo = new HashMap<>();
            strategyInfo.put("code", method.getCode());
            strategyInfo.put("description", method.getDescription());
            strategyInfo.put("strategyName", strategy.getStrategyName());
            strategyInfo.put("strategyDescription", strategy.getStrategyDescription());
            strategyInfo.put("available", true);
            
            return ResponseEntity.ok(strategyInfo);
            
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", "策略未找到或不可用");
            error.put("message", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}