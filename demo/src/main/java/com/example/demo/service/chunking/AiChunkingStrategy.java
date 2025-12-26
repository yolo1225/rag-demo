package com.example.demo.service.chunking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.service.DeepSeekService;
import com.example.demo.service.EmbeddingService;
import com.example.demo.util.VectorUtil;

/**
 * AI智能分块策略
 */
@Component
public class AiChunkingStrategy implements ChunkingStrategy {

    @Autowired
    private EmbeddingService embeddingService;

    @Autowired
    private DeepSeekService deepSeekService;
    private static final int CHUNK_SIZE = 1024;
    @Override
    public List<DocumentVector> chunk(File file, String content) {
        List<DocumentVector> result = new ArrayList<>();
        
        try {
            List<String> aiChunks = processTextWithQuestions(content);
            
            for (int i = 0; i < aiChunks.size(); i++) {
                String chunk = aiChunks.get(i);
                if (chunk.trim().isEmpty()) {
                    continue;
                }
                
                try {
                    DocumentVector vector = createDocumentVector(file, chunk, i);
                    result.add(vector);
                } catch (Exception e) {
                    System.err.println("警告：无法为AI文本块生成向量: " + e.getMessage());
                }
            }
            
            System.out.println("AI智能分块完成: " + file.getFileName() + ", 块数量: " + result.size());
            return result;
            
        } catch (Exception e) {
            System.err.println("AI智能分块失败: " + e.getMessage());
            throw new RuntimeException("AI智能分块失败", e);
        }
    }
    
    private DocumentVector createDocumentVector(File file, String content, int index) {
        float[] embedding = embeddingService.generateEmbedding(content);
        
        DocumentVector vector = new DocumentVector();
        vector.setContent(content);
        vector.setFile(file);
        vector.setKnowledgeBase(file.getKnowledgeBase());
        vector.setEmbedding(embedding);
        vector.setCreatedAt(LocalDateTime.now());
        vector.setMetadata(VectorUtil.buildMetadata(file, content, index, "AI"));

        vector.setChunkType("ai");
        vector.setChunkLevel(3);
        vector.setPositionStart(0);
        vector.setPositionEnd(content.length());
        return vector;
    }

    @Override
    public String getStrategyName() {
        return "AI";
    }

    @Override
    public String getStrategyDescription() {
        return "AI智能分块";
    }
    public List<String> processTextWithQuestions(String text) {
        String chunkprompt = String.format("你是一个智能分块助手，根据你的判断" + 
        "，将输入的文本进行分块，每个分块的长度为" + CHUNK_SIZE + "并且保持句子完整，语义完整" + "每个分块用两个换行符分隔。\n" + "原始文本：%s",
        text);
        // 调用DeepSeekService分块
        String chunks = deepSeekService.generateText(chunkprompt);
        // 解析分块结果
        List<String> chunkList = Arrays.asList(chunks.split("\n\n"));
        
        // 调用大模型对每个分块生成三个问题并保存到对应分块的后面
        for (int i = 0; i < chunkList.size(); i++) {
            String chunk = chunkList.get(i);
            // 构造问题提示词
            String questionPrompt = String.format("你是一个问题助手，根据输入的文本生成三个问题。\n" + "原始文本：%s", chunk);
            // 调用大模型生成问题
            String questions = deepSeekService.generateText(questionPrompt);
            // 保存问题到分块后面
            chunkList.set(i, chunk + "\n问题：" + questions);
        }
        
        return chunkList;
    }
}