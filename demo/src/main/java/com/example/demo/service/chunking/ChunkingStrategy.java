package com.example.demo.service.chunking;

import java.util.List;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;

/**
 * 分块策略接口
 */
public interface ChunkingStrategy {
    
    /**
     * 执行分块策略
     * @param file 文件对象
     * @param content 文本内容
     * @return 分块后的文档向量列表
     */
    List<DocumentVector> chunk(File file, String content);
    
    /**
     * 获取策略名称
     * @return 策略名称
     */
    String getStrategyName();
    
    /**
     * 获取策略描述
     * @return 策略描述
     */
    String getStrategyDescription();
}