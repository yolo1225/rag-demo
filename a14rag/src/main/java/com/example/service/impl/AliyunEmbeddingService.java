package com.example.service.impl;

import com.alibaba.dashscope.embeddings.*;
import com.alibaba.dashscope.exception.NoApiKeyException;
import com.example.service.EmbeddingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
@Slf4j
@Service
public class AliyunEmbeddingService implements EmbeddingService {
    @Override
    public List<Double> generateEmbedding(String text) throws Exception {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("输入文本不能为空");
        }
        try {

            // 构建请求参数
            TextEmbeddingParam param = TextEmbeddingParam
                    .builder()
                    .model("text-embedding-v4")
                    // 输入文本
                    .texts(Collections.singleton(text))
                    .build();

            // 创建模型实例并调用
            TextEmbedding textEmbedding = new TextEmbedding();
            TextEmbeddingResult result = textEmbedding.call(param);

            // 输出结果
            return result.getOutput().getEmbeddings().getFirst().getEmbedding();


        } catch (NoApiKeyException e) {
            log.info("调用 API 时发生异常:{} ",e.getMessage());
            throw e;

        }

    }

    @Override
    public List<List<Double>> batchGenerateEmbeddings(List<String> texts) throws Exception {
        List<List<Double>> vectors = new ArrayList<>();
        for (String text : texts) {
            try {
                List<Double> vector = generateEmbedding(text);
                if (vector != null) {
                    vectors.add(vector);
                } else {
                    // 处理生成失败的情况，添加空向量或抛出异常
                    vectors.add(new ArrayList<>());
                }
            } catch (Exception e) {
                log.error("生成文本嵌入失败: {}", e.getMessage());
                // 可以选择抛出异常或添加空向量
                vectors.add(new ArrayList<>());
            }
        }
        return vectors;
    }
}
