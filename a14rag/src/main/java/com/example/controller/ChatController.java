package com.example.controller;

import com.example.entity.Result;
import com.example.entity.User;
import com.example.mapper.KnowledgeBaseMapper;
import com.example.service.ChatService;
import com.example.service.RetrievalService;
import com.example.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api")
public class ChatController {
    @Autowired
    private ChatService chatService;
    @Autowired
    private RetrievalService retrievalService;
    @Autowired
    private UserService userService;
    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @PostMapping("/chat")
    public Result chat(@RequestHeader(value = "Authorization", required = false) String authorization,
                       @RequestBody Map<String, Object> request){
        User currentUser = userService.requireCurrentUser(authorization);
        try {
            String question = (String) request.get("question");
            String format = request.containsKey("format") ? (String) request.get("format") : "default";
            String kbId = request.containsKey("knowledgeBaseId") ? (String) request.get("knowledgeBaseId") : null;
            boolean enableQueryTransformation = request.containsKey("enableQueryTransformation") ? (Boolean) request.get("enableQueryTransformation") : false;
            log.info("发送问题：{}, enableQueryTransformation: {}", question, enableQueryTransformation);
            String type = "text";
            String answer = "";
            if (kbId != null) {
                // 检查权限
                var kb = knowledgeBaseMapper.getKnowledgeBaseById(kbId);
                if (kb == null) {
                    return Result.error("知识库不存在");
                }
                if (!"SUPER".equals(currentUser.getRole()) && !currentUser.getId().equals(kb.getCreatedBy())) {
                    return Result.error("无权限访问该知识库");
                }
                // 使用 RAG 模式回答
                Map<String, Object> ragResult = chatService.ragChat(question, kbId, 20, enableQueryTransformation);
                answer = (String) ragResult.get("answer");
                List<Map<String, Object>> contexts = (List<Map<String, Object>>) ragResult.get("contexts");
                
                Map<String, Object> response = new HashMap<>();
                Map<String, Object> answerObj = new HashMap<>();
                answerObj.put("type", type);
                answerObj.put("content", answer);
                response.put("answer", answerObj);
                response.put("contexts", contexts);
                return Result.success(response);
            }else {
                // 不使用知识库：直接走通用问答
                if (enableQueryTransformation) {
                    // 应用查询转换
                    List<String> transformedQueries = chatService.transformQuery(question);
                    if (!transformedQueries.isEmpty() && !transformedQueries.get(0).equals(question)) {
                        // 使用转换后的问题
                        question = transformedQueries.get(0);
                        log.info("使用转换后的问题：{}", question);
                    }
                }
                answer = chatService.chat(question);
                Map<String, Object> response = new HashMap<>();
                Map<String, Object> answerObj = new HashMap<>();
                answerObj.put("type", type);
                answerObj.put("content", answer);
                response.put("answer", answerObj);
                response.put("contexts", new ArrayList<>());
                return Result.success(response);
            }
        } catch (Exception e) {
            log.error("聊天失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }
    // 添加获取上下文信息的接口
    @GetMapping("/knowledge-base/{id}/search/rag")
    public Result searchRag(@RequestHeader(value = "Authorization", required = false) String authorization,
                            @PathVariable("id") String kbId,
                            @RequestParam("query") String query,
                            @RequestParam(value = "limit", defaultValue = "6") int limit,
                            @RequestParam(value = "threshold", defaultValue = "0.5") double threshold,
                            @RequestParam(value = "topK", defaultValue = "false") boolean topK,
                            @RequestParam(value = "useQueryTransform", defaultValue = "true") boolean useQueryTransform) {
        List<String> querys = new ArrayList<>();
        querys.add(query);
        if(useQueryTransform){
            querys = chatService.transformQuery(query);
        }
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            // 检查权限
            var kb = knowledgeBaseMapper.getKnowledgeBaseById(kbId);
            if (kb == null) {
                return Result.error("知识库不存在");
            }
            if (!"SUPER".equals(currentUser.getRole()) && !currentUser.getId().equals(kb.getCreatedBy())) {
                return Result.error("无权限访问该知识库");
            }
            // 调用检索服务获取上下文信息
            var results = retrievalService.search(querys, kbId, limit);

            // 构建上下文响应
            List<Map<String, Object>> contexts = new ArrayList<>();
            for (var result : results) {
                if (result.getSimilarity() >= threshold) {
                    Map<String, Object> context = new HashMap<>();
                    context.put("source", "知识库文件"); // 可以从结果中获取更详细的来源信息
                    context.put("similarity", result.getSimilarity());
                    context.put("content", result.getContent());
                    contexts.add(context);
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("contexts", contexts);
            return Result.success(response);
        } catch (Exception e) {
            log.error("获取上下文信息失败: {}", e.getMessage(), e);
            return Result.error(e.getMessage());
        }
    }

//    @PostMapping("/rag-chat")
//    public Result ragChat(@RequestHeader(value = "Authorization", required = false) String authorization,
//                          @RequestBody Map<String, Object> request){
//        String question = (String) request.get("question");
//        String kbId = (String) request.get("kbId");
//        int topK = request.containsKey("topK") ? Integer.parseInt(request.get("topK").toString()) : 3;
//
//        log.info("发送RAG问题：{}, 知识库ID: {}, topK: {}", question, kbId, topK);
//
//        String type = "text";
//        String answer = chatService.ragChat(question, kbId, topK);
//
//        Map<String, Object> response = new HashMap<>();
//        Map<String, Object> answerObj = new HashMap<>();
//        answerObj.put("type", type);
//        answerObj.put("content", answer);
//        response.put("answer", answerObj);
//        return Result.success(response);
//    }
}
