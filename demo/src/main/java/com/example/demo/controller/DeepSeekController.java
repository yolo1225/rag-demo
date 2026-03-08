package com.example.demo.controller;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.User;
import com.example.demo.service.DeepSeekService;
import com.example.demo.service.FileService;
import com.example.demo.service.KnowledgeBaseService;
import com.example.demo.service.RankingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.ArrayList;
import com.example.demo.util.VectorUtil;
import com.example.demo.service.UserService;
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:5173")
public class DeepSeekController {

    @Autowired
    private DeepSeekService deepSeekService;

    @Autowired
    private FileService fileService;

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @Autowired
    private RankingService rankingService;

    @Autowired
    private UserService userService;

    private ExecutorService executorService = Executors.newCachedThreadPool();

    @PostMapping("/chat")
    public Map<String, Object> chat(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody Map<String, Object> request) {
        String question = (String) request.get("question");
        String format = request.containsKey("format") ? (String) request.get("format") : "default";
        Long knowledgeBaseId = request.containsKey("knowledgeBaseId") ? Long.valueOf(request.get("knowledgeBaseId").toString()) : null;

        long startTime = System.currentTimeMillis();
        String answer;
        String type = "text";
        boolean enableQueryExpansion = request.containsKey("enableQueryExpansion") ? (Boolean) request.get("enableQueryExpansion") : true;

        if (knowledgeBaseId != null) {
            try {
                // 选择了知识库时：必须校验登录态与知识库访问权限
                User currentUser = userService.requireCurrentUser(authorization);
                knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
                List<String> queries = new ArrayList<>();
                queries.add(question);
                // 根据enableQueryExpansion参数决定是否执行查询扩展
                if (enableQueryExpansion) {
                    queries.addAll(fileService.expandQuery(question));
                }

                // 初次召回
                List<DocumentVector> results = fileService.searchWithMultipleQueries(
                        knowledgeBaseId, queries, fileService.getRagTopK());

                // 统一重排序：只排序一次
                results = rankingService.rerankDocuments(question, results, fileService.getRagTopK());

                // 直接截取前 N 作为上下文来源
                int finalTopN = Math.min(fileService.getRagTopK(), results.size());
                List<DocumentVector> topDocs = results.subList(0, finalTopN);

                // 仅用于相关性判断的阈值
                float[] queryEmbedding = fileService.getEmbeddingService().generateEmbedding(question);
                float maxSimilarity = 0.0f;
                for (DocumentVector doc : topDocs) {
                    float sim = VectorUtil.calculateCosineSimilarity(queryEmbedding, doc.getEmbedding());
                    if (sim > maxSimilarity) {
                        maxSimilarity = sim;
                    }
                }
                float threshold = 0.5f;
                boolean hasRelevant = !topDocs.isEmpty() && maxSimilarity >= threshold;

                if (hasRelevant) {
                    // 有足够相关片段：拼接上下文提示词，让大模型“基于知识库内容”作答
                    StringBuilder prompt = new StringBuilder();
                    prompt.append("用户问题: ").append(question).append("\n\n");
                    prompt.append("相关知识库内容:\n");
                    for (int i = 0; i < topDocs.size(); i++) {
                        DocumentVector doc = topDocs.get(i);
                        prompt.append("文档").append(i + 1).append(": ").append(doc.getContent()).append("\n\n");
                    }
                    prompt.append("请结合以上知识库内容回答用户问题；如上下文不足，可补充通用知识。");

                    if ("deepseek_style".equals(format)) {
                        answer = deepSeekService.askWithFormat(prompt.toString(), "deepseek_style");
                    } else {
                        answer = deepSeekService.ask(prompt.toString());
                    }
                } else {
                    // 片段相关性不足：退化为通用问答（不喂知识库上下文）
                    if ("deepseek_style".equals(format)) {
                        answer = deepSeekService.askWithFormat(question, "deepseek_style");
                    } else {
                        answer = deepSeekService.ask(question);
                    }
                }
            } catch (Exception e) {
                // 任意环节失败（鉴权、检索、重排、向量化等）时：退化为通用问答，保证可用性
                if ("deepseek_style".equals(format)) {
                    answer = deepSeekService.askWithFormat(question, "deepseek_style");
                } else {
                    answer = deepSeekService.ask(question);
                }
            }
        } else {
            // 不使用知识库：直接走通用问答
            if ("deepseek_style".equals(format)) {
                answer = deepSeekService.askWithFormat(question, "deepseek_style");
            } else {
                answer = deepSeekService.ask(question);
            }
        }

        type = deepSeekService.detectType(answer);
        long endTime = System.currentTimeMillis();
        long responseTime = (endTime - startTime) / 1000;

        Map<String, Object> response = new HashMap<>();
        Map<String, Object> answerObj = new HashMap<>();
        answerObj.put("type", type);
        answerObj.put("content", answer);
        response.put("answer", answerObj);
        response.put("responseTime", responseTime);
        return response;
    }

    @GetMapping("/knowledge-bases")
    public Map<String, Object> getKnowledgeBases(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        Map<String, Object> response = new HashMap<>();
        try {
            // 获取知识库列表：按当前用户权限返回（SUPER 全量，普通用户仅本人）
            User currentUser = userService.requireCurrentUser(authorization);
            response.put("knowledgeBases", knowledgeBaseService.getKnowledgeBaseListForUser(currentUser));
            response.put("success", true);
        } catch (Exception e) {
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return response;
    }

    @PostMapping("/chat/stream")
    public SseEmitter chatStream(@RequestBody Map<String, String> request) {
        String question = request.get("question");
        SseEmitter emitter = new SseEmitter(180000L);
        executorService.execute(() -> {
            try {
                long startTime = System.currentTimeMillis();
                deepSeekService.askStream(question, chunk -> {
                    try {
                        String type = deepSeekService.detectType(chunk);
                        Map<String, Object> chunkObj = new HashMap<>();
                        chunkObj.put("type", type);
                        chunkObj.put("content", chunk);
                        emitter.send(SseEmitter.event().name("message").data(chunkObj));
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                });
                long endTime = System.currentTimeMillis();
                long responseTime = (endTime - startTime) / 1000;
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("responseTime", responseTime);
                emitter.send(SseEmitter.event().name("done").data(metadata));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

}
