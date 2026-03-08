package com.example.service;

import com.example.entity.*;
import com.example.mapper.FileChunkMapper;
import com.example.mapper.VectorStoreMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RetrievalService {
    @Autowired
    private EmbeddingService embeddingService;
    @Autowired
    private FileChunkMapper fileChunkMapper;
    @Autowired
    private VectorStoreMapper vectorStoreMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();
    /**
     * 检索相似文本块
     * @param querys 用户问题
     * @param kbId 知识库ID
     * @param topK 返回的topK个结果
     * @return 检索结果列表
     */
    public List<RetrievalResult> search(List<String> querys, String kbId, int topK) {
        return search(querys, kbId, topK, 0.5);
    }


    /**
     * 构建完整的上下文，包括父块信息
     * @param results 检索结果列表
     * @return 完整的上下文
     */
    public String buildContext(List<RetrievalResult> results) {
        StringBuilder context = new StringBuilder();

        for (RetrievalResult result : results) {
            // 检查是否为父块
            boolean isParent = false;
            try {
                Map<String, Object> metadata = objectMapper.readValue(
                        result.getMetadata(), new TypeReference<Map<String, Object>>() {});
                // 检查分块策略是否为父子模式
                String chunkingMethod = (String) metadata.get("chunkingMethod");
                if ("parent-child".equals(chunkingMethod)) {
                    // 检查是否为父块
                    Integer level = (Integer) metadata.get("level");
                    isParent = level != null && level == 0;
                }
                // 添加总结
                if (metadata.containsKey("summary")) {
                    context.append("### 总结\n");
                    context.append(metadata.get("summary"));
                    context.append("\n");
                }

                // 添加问题
                if (metadata.containsKey("questions")) {
                    List<String> questions = (List<String>) metadata.get("questions");
                    if (questions != null && !questions.isEmpty()) {
                        context.append("### 相关问题\n");
                        for (String question : questions) {
                            context.append("- ").append(question).append("\n");
                        }
                        context.append("\n");
                    }
                }
            } catch (Exception e) {
                // 解析元数据失败，忽略
            }

            // 如果是父块，则跳过
            if (isParent) {
                continue;
            }

            // 添加子块内容
            context.append("### 相关信息\n");
            context.append(result.getContent());
            context.append("\n");

            // 检查是否有父块，如果有则添加父块内容作为上下文
            try {
                Map<String, Object> metadata = objectMapper.readValue(
                        result.getMetadata(), new TypeReference<Map<String, Object>>() {});
                // 检查分块策略是否为父子模式
                String chunkingMethod = (String) metadata.get("chunkingMethod");
                if ("parent-child".equals(chunkingMethod)) {
                    // 检查是否有父块
                    String parentId = (String) metadata.get("parentId");
                    if (parentId != null && !parentId.isEmpty()) {
                        FileChunk parentChunk = fileChunkMapper.getChunkById(parentId);
                        if (parentChunk != null) {
                            context.append("### 上下文信息\n");
                            context.append(parentChunk.getContent());
                            context.append("\n");
                        }
                    }
                }
            } catch (Exception e) {
                // 解析元数据失败，忽略
            }

            context.append("\n");
        }

        return context.toString();
    }
    /**
     * 检查是否为父块
     * @param chunk 文件分块
     * @return 是否为父块
     */
    private boolean isParentChunk(FileChunk chunk) {
        try {
            Map<String, Object> metadata = objectMapper.readValue(
                    chunk.getMetadata(), new TypeReference<Map<String, Object>>() {});
            Integer level = (Integer) metadata.get("level");
            return level != null && level == 0;
        } catch (Exception e) {
            // 解析元数据失败，默认不是父块
            return false;
        }
    }
    /**
     * 解析向量字符串为Double列表
     * @param vectorStr 向量字符串
     * @return Double列表
     */
    private List<Double> parseVector(String vectorStr) {
        try {
            if (vectorStr == null || vectorStr.isEmpty()) {
                return null;
            }

            // 处理不同格式的向量字符串
            String cleaned = vectorStr.trim();

            // 移除首尾的方括号或其他特殊字符
            if (cleaned.startsWith("[")) {
                cleaned = cleaned.substring(1);
            }
            if (cleaned.endsWith("]")) {
                cleaned = cleaned.substring(0, cleaned.length() - 1);
            }

            if (cleaned.isEmpty()) {
                return null;
            }

            // 分割并转换为Double
            String[] parts = cleaned.split(",");
            List<Double> vector = new ArrayList<>();
            for (String part : parts) {
                String trimmedPart = part.trim();
                if (!trimmedPart.isEmpty()) {
                    vector.add(Double.parseDouble(trimmedPart));
                }
            }

            return vector.isEmpty() ? null : vector;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 计算余弦相似度
     * @param vec1 向量1
     * @param vec2 向量2
     * @return 相似度
     */
    private double calculateCosineSimilarity(List<Double> vec1, List<Double> vec2) {
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;

        for (int i = 0; i < vec1.size() && i < vec2.size(); i++) {
            dotProduct += vec1.get(i) * vec2.get(i);
            norm1 += vec1.get(i) * vec1.get(i);
            norm2 += vec2.get(i) * vec2.get(i);
        }

        norm1 = Math.sqrt(norm1);
        norm2 = Math.sqrt(norm2);

        if (norm1 == 0 || norm2 == 0) {
            return 0.0;
        }

        return dotProduct / (norm1 * norm2);
    }
    /**
     * 检索相似文本块
     * @param queries 用户问题列表
     * @param kbId 知识库ID
     * @param topK 返回的topK个结果
     * @param threshold 相似度阈值
     * @return 检索结果列表
     */
    public List<RetrievalResult> search(List<String> queries, String kbId, int topK, double threshold) {
        try {
            // 参数验证
            if (queries == null || queries.isEmpty()) {
                throw new IllegalArgumentException("查询不能为空");
            }
            if (kbId == null || kbId.isEmpty()) {
                throw new IllegalArgumentException("知识库ID不能为空");
            }
            if (topK <= 0) {
                throw new IllegalArgumentException("topK必须大于0");
            }
            if (threshold < 0 || threshold > 1) {
                throw new IllegalArgumentException("阈值必须在0到1之间");
            }

            // 生成查询向量列表
            List<List<Double>> queryVectors = new ArrayList<>();
            for (String query : queries) {
                List<Double> queryVector = embeddingService.generateEmbedding(query);
                queryVectors.add(queryVector);
            }

            // 获取指定知识库的所有分块
            List<FileChunk> chunks = fileChunkMapper.getChunksByKbId(kbId);

            // 获取所有分块的ID
            List<String> chunkIds = chunks.stream()
                    .map(FileChunk::getId)
                    .collect(Collectors.toList());

            // 批量获取向量
            Map<String, VectorStore> vectorMap = new HashMap<>();
            if (!chunkIds.isEmpty()) {
                List<VectorStore> allVectors = vectorStoreMapper.getVectorsByChunkIds(chunkIds);
                vectorMap = allVectors.stream()
                        .collect(Collectors.toMap(VectorStore::getChunkId, v -> v));
            }

            // 计算相似度
            List<RetrievalResult> results = new ArrayList<>();
            for(FileChunk chunk : chunks){
                // 从map中获取分块对应的向量
                VectorStore vector = vectorMap.get(chunk.getId());
                if (vector == null) {
                    continue;
                }

                List<Double> chunkVector = parseVector(vector.getEmbedding());
                if (chunkVector == null || chunkVector.isEmpty()) {
                    continue;
                }

                // 计算与所有查询向量的相似度，取最大值
                double maxSimilarity = 0.0;
                for (List<Double> queryVector : queryVectors) {
                    double similarity = calculateCosineSimilarity(queryVector, chunkVector);
                    if (similarity > maxSimilarity) {
                        maxSimilarity = similarity;
                    }
                }

                // 阈值过滤
                if (maxSimilarity > threshold) {
                    RetrievalResult result = new RetrievalResult();
                    result.setChunkId(chunk.getId());
                    result.setFileId(chunk.getFileId());
                    result.setContent(chunk.getContent());
                    result.setSimilarity((float) maxSimilarity);
                    result.setMetadata(chunk.getMetadata());
                    results.add(result);
                }
            }

            // 排序并返回前topK结果
            results.sort((a, b) -> Float.compare(b.getSimilarity(), a.getSimilarity()));
            return results.stream().limit(topK).collect(Collectors.toList());

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("检索失败: " + e.getMessage(), e);
        }
    }

}