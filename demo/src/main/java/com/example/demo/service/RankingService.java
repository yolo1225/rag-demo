package com.example.demo.service;

import com.example.demo.entity.DocumentVector;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.springframework.stereotype.Service;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RankingService {

    private static final String API_KEY;
    private static final String RERANK_URL;
    private static final String RERANK_MODEL;

    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(30))
            .build();
    private static final Gson gson = new Gson();

    static {
        Properties properties = new Properties();
        try {
            var is = RankingService.class.getResourceAsStream("/config.properties");
            properties.load(is);
            API_KEY = properties.getProperty("aliyun_api_key");
            RERANK_URL = properties.getProperty("ali.rerank.url");
            RERANK_MODEL = properties.getProperty("ali.rerank.model");
            if (API_KEY == null || RERANK_URL == null || RERANK_MODEL == null) {
                throw new RuntimeException("文本排序配置缺失：key/ali.rerank.url/ali.rerank.model");
            }
        } catch (Exception e) {
            throw new RuntimeException("加载文本排序配置失败", e);
        }
    }

    /**
     * 调用阿里云 rerank 接口，按相关性重新排序并返回 topK 条结果
     */
    public List<DocumentVector> rerankDocuments(String query, List<DocumentVector> candidates, int topK) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        try {
            /* 构造阿里云要求的入参：documents 必须是 List<String> */
            List<String> docTexts = candidates.stream()
                    .map(DocumentVector::getContent)
                    .collect(Collectors.toList());

            Map<String, Object> input = new HashMap<>();
            input.put("query", query);
            input.put("documents", docTexts);

            Map<String, Object> body = new HashMap<>();
            body.put("model", RERANK_MODEL);
            body.put("input", input);

            String json = gson.toJson(body);
            // System.err.println("【Rerank Request JSON】" + json);   // 调试打印

            /*发送请求 */
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(RERANK_URL))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + API_KEY)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                System.err.println("文本排序接口返回非200: " + response.statusCode() + " " + response.body());
                return candidates.stream().limit(topK).toList();
            }

            /* 3. 解析结果 */
            Type mapType = new TypeToken<Map<String, Object>>() {
            }.getType();
            Map<String, Object> resp = gson.fromJson(response.body(), mapType);

            List<Map<String, Object>> results = null;
            if (resp.containsKey("output") && resp.get("output") instanceof Map) {
                Map<?, ?> output = (Map<?, ?>) resp.get("output");
                Object r = output.get("results");
                if (r instanceof List) {
                    Type listType = new TypeToken<List<Map<String, Object>>>() {
                    }.getType();
                    results = gson.fromJson(gson.toJsonTree(r), listType);
                }
            } else if (resp.containsKey("results") && resp.get("results") instanceof List) {
                Type listType = new TypeToken<List<Map<String, Object>>>() {
                }.getType();
                results = gson.fromJson(gson.toJsonTree(resp.get("results")), listType);
            }

            if (results == null || results.isEmpty()) {
                return candidates.stream().limit(topK).toList();
            }

            /* 4. 按返回的 index 排序并取 topK */
            List<Integer> order = new ArrayList<>();
            Map<Integer, Double> scoreMap = new HashMap<>();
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
                    order.add(idx);
                    if (score != null) {
                        scoreMap.put(idx, score);
                    }
                }
            }
            //按分数降序排列
            order.sort((a, b) -> Double.compare(scoreMap.getOrDefault(b, 0.0), scoreMap.getOrDefault(a, 0.0)));

            List<DocumentVector> reranked = new ArrayList<>();
            for (Integer idx : order) {
                if (idx >= 0 && idx < candidates.size()) {
                    reranked.add(candidates.get(idx));
                }
                if (reranked.size() >= topK) {
                    break;
                }
            }
            return reranked.isEmpty() ? candidates.stream().limit(topK).toList() : reranked;

        } catch (Exception e) {
            System.err.println("文本排序调用异常: " + e.getMessage());
            e.printStackTrace();
            return candidates.stream().limit(topK).toList();
        }
    }
}
