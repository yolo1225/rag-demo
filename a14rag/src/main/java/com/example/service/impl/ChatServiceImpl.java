package com.example.service.impl;

import com.alibaba.dashscope.aigc.generation.Generation;
import com.alibaba.dashscope.aigc.generation.GenerationParam;
import com.alibaba.dashscope.aigc.generation.GenerationResult;
import com.alibaba.dashscope.common.Message;
import com.alibaba.dashscope.common.Role;
import com.example.service.ChatService;
import com.example.service.RetrievalService;
import com.example.service.RankingService;
import io.reactivex.Flowable;
import io.reactivex.schedulers.Schedulers;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

@Slf4j
@Service
public class ChatServiceImpl implements ChatService {
    @Autowired
    private RetrievalService retrievalService;
    @Autowired
    private RankingService rankingService;
    @Override
    public String chat(String question){
        // 检查是否需要重新提问
        if (question.equals("请重新问")) {
            return "您的问题不够清晰，请尝试更具体地描述您的问题，以便我能更好地为您解答。";
        }
        
        // 1. 获取 API Key
        String apiKey = System.getenv("DASHSCOPE_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            return ("请设置环境变量 DASHSCOPE_API_KEY");
        }

        // 2. 初始化 Generation 实例
        Generation gen = new Generation();
        CountDownLatch latch = new CountDownLatch(1);

        // 3. 构建请求参数
        GenerationParam param = GenerationParam.builder()
                .apiKey(apiKey)
                .model("qwen-plus")
                .messages(Arrays.asList(
                        Message.builder()
                                .role(Role.USER.getValue())
                                .content(question)
                                .build()
                ))
                .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                .incrementalOutput(true) // 开启增量输出，流式返回
                .build();
        // 4. 发起流式调用并处理响应
        try {
            Flowable<GenerationResult> result = gen.streamCall(param);
            StringBuilder fullContent = new StringBuilder();
            result
                    .subscribeOn(Schedulers.io()) // IO线程执行请求
                    .observeOn(Schedulers.computation()) // 计算线程处理响应
                    .subscribe(
                            // onNext: 处理每个响应片段
                            message -> {
                                String content = message.getOutput().getChoices().get(0).getMessage().getContent();
                                String finishReason = message.getOutput().getChoices().get(0).getFinishReason();
                                // 生成内容

                                fullContent.append(content);
                                // 当 finishReason 不为 null 时，表示是最后一个 chunk，输出用量信息
                                if (finishReason != null && !"null".equals(finishReason)) {
                                    System.out.println("\n--- 请求用量 ---");
                                    System.out.println("输入 Tokens：" + message.getUsage().getInputTokens());
                                    System.out.println("输出 Tokens：" + message.getUsage().getOutputTokens());
                                }
                                System.out.flush(); // 立即刷新输出
                            },
                            // onError: 处理错误
                            error -> {
                                log.info("\n请求失败: " + error.getMessage());
                                latch.countDown();
                            },
                            // onComplete: 完成回调
                            () -> {
                                System.out.println(); // 换行
                                // System.out.println("完整响应: " + fullContent.toString());
                                latch.countDown();
                            }
                    );
            // 主线程等待异步任务完成
            latch.await();
            log.info("程序执行完成");
            log.info("大模型回答：{}",fullContent);

            return fullContent.toString();

        } catch (Exception e) {
            log.error("请求异常: {}" ,e.getMessage());
            return "抱歉，调用大模型时出现错误: " + e.getMessage();
        }

    }

    @Override
    public Map<String, Object> ragChat(String question, String kbId, int topK, boolean enableQueryTransformation) {
            List<String> querys;
            if (enableQueryTransformation) {
                querys = transformQuery(question);
                // 检查是否需要重新提问
                if (!querys.isEmpty() && querys.get(0).equals("请重新问")) {
                    Map<String, Object> result = new HashMap<>();
                    result.put("answer", "您的问题不够清晰，请尝试更具体地描述您的问题，以便我能更好地为您解答。");
                    result.put("contexts", new ArrayList<>());
                    return result;
                }
            } else {
                // 不使用查询转换时，只使用原始问题
                querys = new ArrayList<>();
                querys.add(question);
            }

            try {
                // 1. 检索相似文本块（先获取20个结果）
                log.info("开始检索相似文本块，问题: {}, 知识库ID: {}, topK: {}, enableQueryTransformation: {}", 
                        question, kbId, topK, enableQueryTransformation);
                var initialResults = retrievalService.search(querys, kbId, 20); // 先获取20个结果
                log.info("检索完成，找到 {} 个相似文本块", initialResults.size());

                // 2. 使用Rerank进行重排序，返回5个最相关的结果
                List<com.example.entity.RetrievalResult> rerankedResults = rankingService.rerankDocuments(question, initialResults, 5);
                log.info("重排序完成，保留 {} 个最相关的文本块", rerankedResults.size());

                // 3. 构建完整的上下文
                String context = retrievalService.buildContext(rerankedResults);
                log.info("上下文构建完成，长度: {}", context.length());

                // 3. 组合 prompt
                String prompt = buildRAGPrompt(question, context);
                log.info("Prompt 构建完成，长度: {}", prompt.length());

                // 4. 调用大模型生成答案
                String answer = chat(prompt);

                // 5. 构建返回结果，包含答案和检索结果
                Map<String, Object> result = new HashMap<>();
                result.put("answer", answer);
                
                // 构建检索结果列表，包含相似度和内容
                List<Map<String, Object>> contexts = new ArrayList<>();
                for (var retrievalResult : rerankedResults) {
                    Map<String, Object> contextItem = new HashMap<>();
                    contextItem.put("source", "知识库文件");
                    contextItem.put("similarity", retrievalResult.getSimilarity());
                    contextItem.put("content", retrievalResult.getContent());
                    contexts.add(contextItem);
                }
                result.put("contexts", contexts);

                return result;

            } catch (Exception e) {
                log.error("RAG 问答失败: {}", e.getMessage(), e);
                Map<String, Object> errorResult = new HashMap<>();
                errorResult.put("answer", "抱歉，处理您的问题时出现错误: " + e.getMessage());
                errorResult.put("contexts", new ArrayList<>());
                return errorResult;
            }


    }

    /**
     * 构建 RAG Prompt
     * @param question 用户问题
     * @param context 上下文信息
     * @return 完整的 Prompt
     */
    private String buildRAGPrompt(String question, String context) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("# 角色: 智能问答助手\n");
        prompt.append("# 任务: 基于提供的上下文信息，回答用户的问题\n");
        prompt.append("# 要求:\n");
        prompt.append("1. 严格基于提供的上下文信息回答，不要添加外部知识\n");
        prompt.append("2. 回答要准确、简洁、清晰\n");
        prompt.append("3. 如果上下文信息不足，无法回答用户问题，请明确说明\n");
        prompt.append("4. 保持友好的语气\n");
        prompt.append("\n");
        prompt.append("# 上下文信息:\n");
        prompt.append(context);
        prompt.append("\n");
        prompt.append("# 用户问题:\n");
        prompt.append(question);
        prompt.append("\n");
        prompt.append("# 回答:");
        return prompt.toString();
    }

    

    /**
     * 转换查询 - 实现语义转换、拆分和重述功能
     *
     * @param query 原始查询
     * @return 转换后的查询列表
     */
    @Override
    public List<String> transformQuery(String query) {
        List<String> transformedQueries = new ArrayList<>();
        transformedQueries.add(query); // 保留原始查询

        try {
            // 查询转换提示词
            String transformPrompt = String.format(
                    "你是一个智能查询转换助手。根据以下用户问题，执行以下任务：\n"
                            + "1. 首先判断用户问题是否清晰可理解。如果问题模糊、歧义或难以理解，请返回'请重新问'。\n"
                            + "2. 如果问题清晰，请执行以下操作之一：\n"
                            + "   a. 如果问题可以通过语义转换变得更明确，请重写问题，给出新的提问句子。\n"
                            + "   b. 如果问题包含多个子问题，请将其拆分为3个或更少的子问题，并列出所有子问题。\n"
                            + "3. 只返回转换结果，不要添加任何解释或说明。\n"
                            + "\n原始查询：%s", query);

            String transformedText = chat(transformPrompt);
            if (transformedText != null && !transformedText.trim().isEmpty()) {
                // 检查是否需要重新提问
                if (transformedText.trim().equals("请重新问")) {
                    transformedQueries.clear();
                    transformedQueries.add("请重新问");
                    return transformedQueries;
                }

                // 处理转换结果
                String[] lines = transformedText.split("\n");
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.equals(query)) {
                        // 移除可能的编号前缀
                        trimmed = trimmed.replaceFirst("^\\d+[.、]\\s*", "");
                        if (!trimmed.isEmpty() && !transformedQueries.contains(trimmed)) {
                            transformedQueries.add(trimmed);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("查询转换失败: {}" ,e.getMessage());
        }
        log.info("查询转换后列表: {}", transformedQueries);
        return transformedQueries;
    }

}
