package com.example.demo.controller;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.User;
import com.example.demo.service.FileService;
import com.example.demo.service.KnowledgeBaseService;
import com.example.demo.service.RankingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.demo.service.ParentChildSearchService;
import com.example.demo.service.UserService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.example.demo.util.VectorUtil;

@RestController
@RequestMapping("/api/knowledge-base/{knowledgeBaseId}/search")
public class VectorSearchController {

    @Autowired
    private FileService fileService;
    @Autowired
    private RankingService rankingService;

    @Autowired
    private ParentChildSearchService parentChildSearchService;

    @Autowired
    private UserService userService;

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @GetMapping
    public ResponseEntity<?> searchDocuments(
            @PathVariable Long knowledgeBaseId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String query,
            @RequestParam(defaultValue = "true") boolean useQueryTransform) {

        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            int topK = fileService.getRagTopK();
            List<DocumentVector> results;
            List<String> transformedQueries;

            if (useQueryTransform) {
                List<String> expansions = fileService.expandQuery(query);
                List<String> queries = new ArrayList<>();
                queries.add(query);
                queries.addAll(expansions);
                results = fileService.searchWithMultipleQueries(knowledgeBaseId, queries, topK);
                transformedQueries = queries;
            } else {
                results = fileService.searchSimilarDocuments(knowledgeBaseId, query, topK);
                transformedQueries = List.of(query);
            }

            float[] queryEmbedding = fileService.getEmbeddingService().generateEmbedding(query);
            List<Map<String, Object>> documentResponse = results.stream().map(vector -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", vector.getId());
                item.put("content", vector.getContent());
                item.put("fileName", vector.getFile().getFileName());
                item.put("fileId", vector.getFile().getId());
                float score = VectorUtil.calculateCosineSimilarity(
                        queryEmbedding,
                        vector.getEmbedding()
                );
                item.put("score", score);
                return item;
            }).collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("documents", documentResponse);
            response.put("originalQuery", query);
            response.put("transformedQueries", transformedQueries);
            response.put("useQueryTransform", useQueryTransform);
            response.put("topK", topK);

            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(Map.of("error", e.getMessage()), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 获取原始向量数据的接口
     */
    @GetMapping("/raw-vectors")
    public ResponseEntity<?> getRawVectors(
            @PathVariable Long knowledgeBaseId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String query,
            @RequestParam(defaultValue = "5") int limit,
            @RequestParam(defaultValue = "true") boolean useQueryTransform) {

        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            Map<String, Object> response = new HashMap<>();
            List<DocumentVector> results;
            List<String> transformedQueries;

            if (useQueryTransform) {
                List<String> expansions = fileService.expandQuery(query);
                List<String> queries = new ArrayList<>();
                queries.add(query);
                queries.addAll(expansions);
                results = fileService.searchWithMultipleQueries(knowledgeBaseId, queries, limit);
                transformedQueries = queries;
            } else {
                results = fileService.searchSimilarDocuments(knowledgeBaseId, query, limit);
                transformedQueries = List.of(query);
            }

            float[] queryEmbedding = fileService.getEmbeddingService().generateEmbedding(query);
            String queryEmbeddingStr = floatArrayToString(queryEmbedding);

            response.put("query", query);
            response.put("queryEmbedding", queryEmbeddingStr);

            response.put("transformedQueries", transformedQueries);

            response.put("results", results.stream().map(vector -> {
                Map<String, Object> item = new HashMap<>();
                item.put("id", vector.getId());
                item.put("content", vector.getContent().substring(0, Math.min(100, vector.getContent().length())) + "...");
                item.put("embedding", vector.getEmbedding());
                // 在结果映射处改为直接调用服务层方法
                item.put("similarity", VectorUtil.calculateCosineSimilarity(
                        queryEmbedding,
                        vector.getEmbedding()
                ));
                return item;
            }).collect(Collectors.toList()));

            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(Map.of("error", e.getMessage()), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 父子模式向量搜索接口
     * 提供更高质量的搜索结果，子块精确匹配，父块提供上下文
     */
    @PostMapping("/search/parent-child")
    public ResponseEntity<?> parentChildVectorSearch(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, Object> request) {
        try {
            String query = (String) request.get("query");
            Long knowledgeBaseId = Long.valueOf(request.get("knowledgeBaseId").toString());
            Integer topK = request.containsKey("topK") ? Integer.valueOf(request.get("topK").toString()) : 5;
            Boolean useHybrid = request.containsKey("useHybrid") ? (Boolean) request.get("useHybrid") : true;

            if (query == null || query.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "查询内容不能为空"));
            }

            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);

            // 假设存在对应的 Service 和 Repository，这里仅做接口定义
            // KnowledgeBase knowledgeBase = knowledgeBaseRepository.findById(knowledgeBaseId).orElse(null);
            // if (knowledgeBase == null) {
            //     return ResponseEntity.badRequest().body(Map.of("error", "知识库不存在"));
            // }

            // List<Map<String, Object>> results;
            // if (useHybrid) {
            //     results = parentChildSearchService.hybridParentChildSearch(query, knowledgeBase, topK);
            // } else {
            //     results = parentChildSearchService.searchWithParentContext(query, knowledgeBase, topK);
            // }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            // response.put("results", results);
            response.put("query", query);
            // response.put("totalResults", results.size());
            response.put("searchMode", useHybrid ? "hybrid" : "parent-child");
            response.put("hasContext", true);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "父子模式搜索失败: " + e.getMessage()));
        }
    }

    /**
     * 将float数组转换为逗号分隔的字符串
     */
    private String floatArrayToString(float[] array) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < array.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(array[i]);
        }
        return sb.toString();
    }

    /**
     * RAG专用召回接口 - 用于检索增强生成 返回格式适合直接用于大模型上下文 支持返回相似度最高的top-k知识片段
     */
    @GetMapping("/rag")
    public ResponseEntity<?> ragRetrieval(
            @PathVariable Long knowledgeBaseId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String query,
            @RequestParam(defaultValue = "6") int limit,
            @RequestParam(defaultValue = "0.7") float threshold,
            @RequestParam(defaultValue = "true") boolean topK,
            @RequestParam(defaultValue = "true") boolean useQueryTransform) {

        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            int backendTopK = fileService.getRagTopK();
            List<DocumentVector> results;
            List<String> transformedQueries;

            if (useQueryTransform) {
                List<String> expansions = fileService.expandQuery(query);
                List<String> queries = new ArrayList<>();
                queries.add(query);
                queries.addAll(expansions);
                results = fileService.searchWithMultipleQueries(knowledgeBaseId, queries, backendTopK);
                transformedQueries = queries;
            } else {
                results = fileService.searchSimilarDocuments(knowledgeBaseId, query, backendTopK);
                transformedQueries = List.of(query);
            }

            // 统一重排序：只排序一次
            List<DocumentVector> reranked = rankingService.rerankDocuments(query, results, backendTopK);

            float[] queryEmbedding = fileService.getEmbeddingService().generateEmbedding(query);
            List<Map<String, Object>> contexts = new ArrayList<>();
            for (DocumentVector v : reranked) {
                float sim = VectorUtil.calculateCosineSimilarity(queryEmbedding, v.getEmbedding());
                if (sim >= threshold) {
                    Map<String, Object> c = new HashMap<>();
                    c.put("content", v.getContent());
                    c.put("source", v.getFile().getFileName());
                    c.put("similarity", sim);
                    contexts.add(c);
                }
            }

            // 仅按重排后的顺序截断，不再按相似度二次排序
            if (topK && contexts.size() > limit) {
                contexts = contexts.subList(0, limit);
            }

            Map<String, Object> response = new HashMap<>();
            response.put("originalQuery", query);
            response.put("transformedQueries", transformedQueries);
            response.put("useQueryTransform", useQueryTransform);
            response.put("contexts", contexts);
            response.put("total", contexts.size());

            return new ResponseEntity<>(response, HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(
                    Map.of("error", e.getMessage(), "query", query),
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

}
