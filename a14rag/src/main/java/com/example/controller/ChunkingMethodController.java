
package com.example.controller;

import com.example.service.ChunkingStrategyService;
import com.example.entity.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/kb")
public class ChunkingMethodController {
    @Autowired
    private ChunkingStrategyService chunkingStrategyService;
    
    @GetMapping("/chunking-methods")
    public Result getChunkingMethods() {
        try {
            return Result.success(chunkingStrategyService.getAllStrategies());
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }
}