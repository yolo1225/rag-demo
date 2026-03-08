package com.example.service;

import com.example.entity.RetrievalResult;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.stream.Collectors;
@Slf4j
@Service
public class RankingService {

    @Value("${aliyun.api.key}")
    private String apiKey;

    @Value("${aliyun.rerank.url}")
    private String rerankUrl;

    @Value("${aliyun.rerank.model}")
    private String rerankModel;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(30))
            .build();
    private final Gson gson = new Gson();

    // 构造方法，用于验证配置
    public RankingService() {
        // 配置验证在运行时进行
    }

    /**
     * 调用阿里云 rerank 接口，按相关性重新排序并返回 topK 条结果
     */
    public List<RetrievalResult> rerankDocuments(String query, List<RetrievalResult> candidates, int topK) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        // 验证配置
        validateConfig();

        try {
            // 验证必要参数
            if (query == null || query.trim().isEmpty()) {
                log.info("查询参数为空");
                return candidates.stream().limit(topK).toList();
            }

            // 构造阿里云要求的入参
            List<String> docTexts = candidates.stream()
                    .map(RetrievalResult::getContent)
                    .filter(Objects::nonNull)
                    .filter(content -> !content.trim().isEmpty())
                    .collect(Collectors.toList());

            if (docTexts.isEmpty()) {
                log.info("文档内容为空");
                return candidates.stream().limit(topK).toList();
            }

            // 构建请求体
            Map<String, Object> body = new HashMap<>();
            body.put("model", rerankModel);
            body.put("documents", docTexts);
            body.put("query", query);
            body.put("top_n", topK);
            body.put("instruct", "Given a web search query, retrieve relevant passages that answer the query.");

            String json = gson.toJson(body);

            // 发送HTTP请求
            HttpRequest request = buildRerankRequest(json);
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            // 检查响应状态
            if (response.statusCode() != 200) {
                log.info("文本排序接口返回非200: {} {}" ,response.statusCode() , response.body());
                return candidates.stream().limit(topK).toList();
            }

            // 解析响应结果
            List<Map<String, Object>> results = parseRerankResponse(response.body());
            if (results == null || results.isEmpty()) {
                log.info("重排序结果为空");
                return candidates.stream().limit(topK).toList();
            }

            // 按返回的分数排序并取 topK
            return rerankByScores(candidates, results, topK);

        } catch (Exception e) {
            log.info("文本排序调用异常: {}" ,e.getMessage());
            e.printStackTrace();
            return candidates.stream().limit(topK).toList();
        }
    }

    /**
     * 验证配置
     */
    private void validateConfig() {
        if (apiKey == null || rerankUrl == null || rerankModel == null) {
            throw new RuntimeException("文本排序配置缺失：aliyun.api.key/aliyun.rerank.url/aliyun.rerank.model");
        }
    }

    /**
     * 构建重排序请求
     */
    private HttpRequest buildRerankRequest(String jsonBody) {
        return HttpRequest.newBuilder()
                .uri(URI.create(rerankUrl))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
    }

    /**
     * 解析重排序响应
     */
    private List<Map<String, Object>> parseRerankResponse(String responseBody) {
        Type mapType = new TypeToken<Map<String, Object>>() {}.getType();
        Map<String, Object> resp = gson.fromJson(responseBody, mapType);

        List<Map<String, Object>> results = null;

        // 尝试从 output.results 解析
        if (resp.containsKey("output") && resp.get("output") instanceof Map) {
            Map<?, ?> output = (Map<?, ?>) resp.get("output");
            Object r = output.get("results");
            if (r instanceof List) {
                Type listType = new TypeToken<List<Map<String, Object>>>() {}.getType();
                results = gson.fromJson(gson.toJsonTree(r), listType);
            }
        }
        // 尝试直接从 results 解析
        else if (resp.containsKey("results") && resp.get("results") instanceof List) {
            Type listType = new TypeToken<List<Map<String, Object>>>() {}.getType();
            results = gson.fromJson(gson.toJsonTree(resp.get("results")), listType);
        }

        return results;
    }

    /**
     * 根据分数重新排序文档
     */
    private List<RetrievalResult> rerankByScores(List<RetrievalResult> candidates, List<Map<String, Object>> results, int topK) {
        Map<Integer, Double> scoreMap = new HashMap<>();
        List<Integer> indices = new ArrayList<>();

        // 提取索引和分数
        for (Map<String, Object> item : results) {
            Integer idx = null;
            Double score = null;

            if (item.get("index") instanceof Number) {
                idx = ((Number) item.get("index")).intValue();
            }
            if (item.get("score") instanceof Number) {
                score = ((Number) item.get("score")).doubleValue();
            }

            if (idx != null) {
                indices.add(idx);
                if (score != null) {
                    scoreMap.put(idx, score);
                }
            }
        }

        // 按分数降序排序
        indices.sort((a, b) -> Double.compare(
                scoreMap.getOrDefault(b, 0.0),
                scoreMap.getOrDefault(a, 0.0)
        ));

        // 构建重新排序后的结果
        List<RetrievalResult> reranked = new ArrayList<>();
        for (Integer idx : indices) {
            if (idx >= 0 && idx < candidates.size()) {
                reranked.add(candidates.get(idx));
            }
            if (reranked.size() >= topK) {
                break;
            }
        }

        return reranked.isEmpty() ? candidates.stream().limit(topK).toList() : reranked;
    }
}