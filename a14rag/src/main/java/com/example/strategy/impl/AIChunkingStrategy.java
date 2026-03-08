package com.example.strategy.impl;

import com.example.entity.TextChunk;
import com.example.service.ChatService;
import com.example.strategy.ChunkingStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;


@Slf4j
@Component("AI")
public class AIChunkingStrategy implements ChunkingStrategy {
    @Autowired
    private ChatService chatService;

    // 超时设置（毫秒）
    private static final int API_TIMEOUT_MS = 60000;
    // 重试次数
    private static final int MAX_RETRIES = 2;
    // 重试间隔（毫秒）
    private static final int RETRY_INTERVAL_MS = 1000;
    // 最大文本长度
    private static final int MAX_TEXT_LENGTH = 10000;

    @Override
    public String getName() {
        return "AI";
    }

    @Override
    public String getLabel() {
        return "AI分块";
    }

    @Override
    public String getDescription() {
        return "基于AI的语义分块，保持内容语义完整性";
    }

    @Override
    public List<TextChunk> chunk(String text, int maxChunkSize, int overlap) {
        List<TextChunk> chunks = new ArrayList<>();

        try {
            // 文本预处理
            String processedText = preprocessText(text);

            // 调用AI进行语义分块
            List<String> semanticChunks = getSemanticChunks(processedText, maxChunkSize);

            // 为每个分块生成总结和问题
            for (int i = 0; i < semanticChunks.size(); i++) {
                String chunkContent = semanticChunks.get(i);

                // 生成总结（带重试）
                String summary = "";
                try {
                    summary = generateSummaryWithRetry(chunkContent);
                } catch (Exception e) {
                    log.warn("生成总结失败: {}", e.getMessage());
                }

                // 生成问题（带重试）
                List<String> questions = List.of();
                try {
                    questions = generateQuestionsWithRetry(chunkContent);
                } catch (Exception e) {
                    log.warn("生成问题失败: {}", e.getMessage());
                }

                // 构建TextChunk对象
                TextChunk chunk = new TextChunk();
                chunk.setId(UUID.randomUUID().toString());
                chunk.setContent(chunkContent);
                chunk.setSize(chunkContent.length());
                chunk.setChunkingStrategy("AI");
                chunk.setChunkIndex(i);

                // 计算起始和结束位置
                int startPos = 0;
                for (int j = 0; j < i; j++) {
                    startPos += semanticChunks.get(j).length();
                }
                chunk.setStartPos(startPos);
                chunk.setEndPos(startPos + chunkContent.length());

                // 添加元数据（包含总结和问题）
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("summary", summary);
                metadata.put("questions", questions);
                chunk.setMetadata(metadata);

                chunks.add(chunk);
            }
        } catch (Exception e) {
            log.error("AI分块失败: {}", e.getMessage(), e);
            // 回退到基于句子边界的分块策略
            log.info("回退到基于句子边界的分块策略");
            chunks = fallbackChunking(text, maxChunkSize, overlap);
        }

        return chunks;
    }

    /**
     * 文本预处理
     */
    private String preprocessText(String text) {
        // 限制文本长度
        if (text.length() > MAX_TEXT_LENGTH) {
            log.warn("文本过长，将截取前{}个字符", MAX_TEXT_LENGTH);
            // 尝试在句子边界处截取
            int lastPeriod = text.lastIndexOf('.', MAX_TEXT_LENGTH);
            int lastSpace = text.lastIndexOf(' ', MAX_TEXT_LENGTH);

            if (lastPeriod > MAX_TEXT_LENGTH * 0.8) {
                return text.substring(0, lastPeriod + 1);
            } else if (lastSpace > MAX_TEXT_LENGTH * 0.8) {
                return text.substring(0, lastSpace + 1);
            } else {
                return text.substring(0, MAX_TEXT_LENGTH);
            }
        }
        return text;
    }

    /**
     * 调用AI进行语义分块
     */
    private List<String> getSemanticChunks(String text, int maxChunkSize) throws Exception {
        // 构建分块提示词
        String prompt = String.format("""
        你是一个专业的文本分块助手，负责将长文本按照语义完整性进行分块。
        
        任务：
        1. 分析以下文本，识别自然的语义边界
        2. 将文本分成多个语义完整的块，每个块的大小尽量接近%d个字符
        3. 确保每个块都是语义完整的，不要在句子中间或逻辑断点处分割
        4. 输出分块结果，每个块用"===CHUNK==="分隔
        
        文本：
        %s
        """, maxChunkSize, text);

        int retries = 0;
        while (retries <= MAX_RETRIES) {
            try {
                // 设置超时
                final CountDownLatch latch = new CountDownLatch(1);
                final String[] contentHolder = new String[1];
                final Exception[] exceptionHolder = new Exception[1];

                Thread thread = new Thread(() -> {
                    try {
                        contentHolder[0] = chatService.chat(prompt);
                    } catch (Exception e) {
                        exceptionHolder[0] = e;
                    } finally {
                        latch.countDown();
                    }
                });

                thread.start();
                if (!latch.await(API_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                    throw new RuntimeException("API调用超时");
                }

                if (exceptionHolder[0] != null) {
                    throw exceptionHolder[0];
                }

                String content = contentHolder[0];

                // 解析分块结果
                String[] parts = content.split("===CHUNK===");
                List<String> chunks = new ArrayList<>();

                for (String part : parts) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        chunks.add(trimmed);
                    }
                }

                return chunks;
            } catch (Exception e) {
                retries++;
                if (retries > MAX_RETRIES) {
                    log.error("AI分块调用失败，已达到最大重试次数: {}", e.getMessage());
                    throw e;
                }
                log.warn("AI分块调用失败，正在重试 ({}/{})...", retries, MAX_RETRIES);
                Thread.sleep(RETRY_INTERVAL_MS * retries);
            }
        }

        throw new RuntimeException("AI分块调用失败");
    }

    /**
     * 为分块生成总结（带重试）
     */
    private String generateSummaryWithRetry(String text) throws Exception {
        int retries = 0;
        while (retries <= MAX_RETRIES) {
            try {
                return generateSummary(text);
            } catch (Exception e) {
                retries++;
                if (retries > MAX_RETRIES) {
                    throw e;
                }
                log.warn("生成总结失败，正在重试 ({}/{})...", retries, MAX_RETRIES);
                Thread.sleep(RETRY_INTERVAL_MS * retries);
            }
        }
        return "";
    }

    /**
     * 为分块生成三个问题（带重试）
     */
    private List<String> generateQuestionsWithRetry(String text) throws Exception {
        int retries = 0;
        while (retries <= MAX_RETRIES) {
            try {
                return generateQuestions(text);
            } catch (Exception e) {
                retries++;
                if (retries > MAX_RETRIES) {
                    throw e;
                }
                log.warn("生成问题失败，正在重试 ({}/{})...", retries, MAX_RETRIES);
                Thread.sleep(RETRY_INTERVAL_MS * retries);
            }
        }
        return List.of();
    }

    /**
     * 为分块生成总结
     */
    private String generateSummary(String text) throws Exception {
        String prompt = String.format("""
        请为以下文本生成一个简洁的总结，突出核心内容：
        
        %s
        """, text);

        final CountDownLatch latch = new CountDownLatch(1);
        final String[] resultHolder = new String[1];
        final Exception[] exceptionHolder = new Exception[1];

        Thread thread = new Thread(() -> {
            try {
                resultHolder[0] = chatService.chat(prompt);
            } catch (Exception e) {
                exceptionHolder[0] = e;
            } finally {
                latch.countDown();
            }
        });

        thread.start();
        if (!latch.await(API_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            throw new RuntimeException("API调用超时");
        }

        if (exceptionHolder[0] != null) {
            throw exceptionHolder[0];
        }

        return resultHolder[0].trim();
    }

    /**
     * 为分块生成三个问题
     */
    private List<String> generateQuestions(String text) throws Exception {
        String prompt = String.format("""
        请基于以下文本生成三个相关的问题，这些问题应该能够从文本中找到答案：
        
        %s
        
        请输出三个问题，每个问题一行。
        """, text);

        final CountDownLatch latch = new CountDownLatch(1);
        final String[] contentHolder = new String[1];
        final Exception[] exceptionHolder = new Exception[1];

        Thread thread = new Thread(() -> {
            try {
                contentHolder[0] = chatService.chat(prompt);
            } catch (Exception e) {
                exceptionHolder[0] = e;
            } finally {
                latch.countDown();
            }
        });

        thread.start();
        if (!latch.await(API_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
            throw new RuntimeException("API调用超时");
        }

        if (exceptionHolder[0] != null) {
            throw exceptionHolder[0];
        }

        String content = contentHolder[0];

        List<String> questions = new ArrayList<>();
        String[] lines = content.split("\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                // 移除可能的编号前缀
                trimmed = trimmed.replaceFirst("^\\d+[.、]\\s*", "");
                if (!trimmed.isEmpty()) {
                    questions.add(trimmed);
                }
            }
        }

        // 确保至少有三个问题
        while (questions.size() < 3) {
            questions.add("关于此内容的相关问题");
        }

        return questions.subList(0, Math.min(3, questions.size()));
    }

    /**
     * 回退分块策略，当AI分块失败时使用
     */
    private List<TextChunk> fallbackChunking(String text, int maxChunkSize, int overlap) {
        List<TextChunk> chunks = new ArrayList<>();
        int start = 0;
        int index = 0;

        while (start < text.length()) {
            int end = Math.min(start + maxChunkSize, text.length());

            // 尝试在句子边界处分割
            if (end < text.length()) {
                int lastPeriod = text.lastIndexOf('.', end);
                int lastComma = text.lastIndexOf(',', end);
                int lastSpace = text.lastIndexOf(' ', end);

                if (lastPeriod > start + maxChunkSize / 2) {
                    end = lastPeriod + 1;
                } else if (lastComma > start + maxChunkSize / 2) {
                    end = lastComma + 1;
                } else if (lastSpace > start + maxChunkSize / 2) {
                    end = lastSpace + 1;
                }
            }

            String chunkContent = text.substring(start, end);

            TextChunk chunk = new TextChunk();
            chunk.setId(UUID.randomUUID().toString());
            chunk.setContent(chunkContent);
            chunk.setSize(chunkContent.length());
            chunk.setChunkingStrategy("AI-fallback");
            chunk.setChunkIndex(index);
            chunk.setStartPos(start);
            chunk.setEndPos(end);

            // 添加基本元数据
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("summary", "");
            metadata.put("questions", List.of());
            chunk.setMetadata(metadata);

            chunks.add(chunk);

            start = end - overlap;
            if (start < 0) start = 0;
            if (start >= end) start = end + 1;
            index++;
        }

        return chunks;
    }

}