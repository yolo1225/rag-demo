package com.example.demo.service.chunking;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.repository.DocumentVectorRepository;
import com.example.demo.service.EmbeddingService;
import com.example.demo.util.SplitterUtil;
import com.example.demo.util.VectorUtil;

/**
 * 父子模式分块策略
 */
@Component
public class ParentChildChunkingStrategy implements ChunkingStrategy {
    @Autowired
    private EmbeddingService embeddingService;

    @Autowired
    private DocumentVectorRepository documentVectorRepository;

    // 父块大小：1024字符
    private static final int PARENT_CHUNK_SIZE = 1024;
    
    // 子块大小：256字符  
    private static final int CHILD_CHUNK_SIZE = 256;
    
    // 重叠大小
    private static final int PARENT_OVERLAP = 0;
    private static final int CHILD_OVERLAP = 0;



    @Override
    public List<DocumentVector> chunk(File file, String content) {
        try {
            List<DocumentVector> parentChunks = createParentChildChunks(file, content, 0);
            System.out.println("父子模式分块完成: " + file.getFileName() + ", 父块数量: " + parentChunks.size());
            return parentChunks;
        } catch (Exception e) {
            System.err.println("父子模式分块失败: " + e.getMessage());
            throw new RuntimeException("父子模式分块失败", e);
        }
    }

    @Override
    public String getStrategyName() {
        return "PARENT_CHILD";
    }

    @Override
    public String getStrategyDescription() {
        return "父子模式分块";
    }

    /**
     * 创建父子模式分块
     * @param file 文件对象
     * @param content 原始内容
     * @param chunkIndex 全局块索引
     * @return 创建的父块列表
     */
    public List<DocumentVector> createParentChildChunks(File file, String content, int chunkIndex) {
        List<DocumentVector> parentChunks = new ArrayList<>();
        
        // 1. 先创建父块（大段落）
        List<String> parentTexts = SplitterUtil.split(content, PARENT_CHUNK_SIZE, PARENT_OVERLAP);
        
        for (int i = 0; i < parentTexts.size(); i++) {
            String parentText = parentTexts.get(i);
            
            // 创建父块
            DocumentVector parentChunk = createParentChunk(file, parentText, chunkIndex + i);
            
            // 2. 为每个父块创建子块（小段落）
            List<String> childTexts = SplitterUtil.split(parentText, CHILD_CHUNK_SIZE, CHILD_OVERLAP);
            List<DocumentVector> childChunks = new ArrayList<>();
            
            for (int j = 0; j < childTexts.size(); j++) {
                String childText = childTexts.get(j);
                DocumentVector childChunk = createChildChunk(file, parentChunk, childText, j);
                childChunks.add(childChunk);
            }
            
            // 保存所有子块
            documentVectorRepository.saveAll(childChunks);
            parentChunk.setChildren(childChunks);
            parentChunks.add(parentChunk);
        }
        
        // 保存所有父块
        documentVectorRepository.saveAll(parentChunks);
        
        return parentChunks;
    }

    /**
     * 创建父块
     */
    private DocumentVector createParentChunk(File file, String content, int chunkIndex) {
        float[] embedding = embeddingService.generateEmbedding(content);
        
        DocumentVector parent = new DocumentVector();
        parent.setContent(content);
        parent.setFile(file);
        parent.setKnowledgeBase(file.getKnowledgeBase());
        parent.setEmbedding(embedding);
        parent.setCreatedAt(LocalDateTime.now());
        
        // 设置父块字段
        parent.setChunkType("parent");
        parent.setChunkLevel(0);
        parent.setPositionStart(0);
        parent.setPositionEnd(content.length());
        
        // 构建元数据
        Map<String, Object> metadata = VectorUtil.buildMetadata(file, content, chunkIndex,"Parent_Child");
        parent.setMetadata(metadata);
        
        return parent;
    }

    /**
     * 创建子块
     */
    private DocumentVector createChildChunk(File file, DocumentVector parent, String content, int childIndex) {
        float[] embedding = embeddingService.generateEmbedding(content);
        
        DocumentVector child = new DocumentVector();
        child.setContent(content);
        child.setFile(file);
        child.setKnowledgeBase(file.getKnowledgeBase());
        child.setEmbedding(embedding);
        child.setCreatedAt(LocalDateTime.now());
        
        // 设置子块字段
        child.setChunkType("child");
        child.setChunkLevel(1);
        child.setParent(parent);
        child.setPositionStart(0); // 将在后续版本中计算
        child.setPositionEnd(content.length());
        
        // 构建元数据
        Map<String, Object> metadata = VectorUtil.buildMetadata(file, content, childIndex, "Parent_Child");
        child.setMetadata(metadata);
        
        return child;
    }


    /**
     * 检索时获取父块上下文
     * 当子块匹配时，返回对应的父块内容以提供更多上下文
     */
    public DocumentVector getParentContext(DocumentVector childChunk) {
        if ("child".equals(childChunk.getChunkType()) && childChunk.getParent() != null) {
            return childChunk.getParent();
        }
        return childChunk; // 如果已经是父块，直接返回
    }

    /**
     * 获取完整的文档层次结构
     */
    public Map<String, Object> getDocumentHierarchy(Long fileId) {
        List<DocumentVector> allChunks = documentVectorRepository.findByFileId(fileId);
        
        Map<String, Object> hierarchy = new HashMap<>();
        List<Map<String, Object>> parents = new ArrayList<>();
        
        for (DocumentVector chunk : allChunks) {
            if ("parent".equals(chunk.getChunkType())) {
                Map<String, Object> parentInfo = new HashMap<>();
                parentInfo.put("id", chunk.getId());
                parentInfo.put("content", chunk.getContent());
                parentInfo.put("metadata", chunk.getMetadata());
                
                // 添加子块信息
                List<Map<String, Object>> childrenInfo = new ArrayList<>();
                if (chunk.getChildren() != null) {
                    for (DocumentVector child : chunk.getChildren()) {
                        Map<String, Object> childInfo = new HashMap<>();
                        childInfo.put("id", child.getId());
                        childInfo.put("content", child.getContent());
                        childInfo.put("metadata", child.getMetadata());
                        childrenInfo.add(childInfo);
                    }
                }
                parentInfo.put("children", childrenInfo);
                parentInfo.put("child_count", childrenInfo.size());
                
                parents.add(parentInfo);
            }
        }
        
        hierarchy.put("parents", parents);
        hierarchy.put("total_parents", parents.size());
        hierarchy.put("parent_chunk_size", PARENT_CHUNK_SIZE);
        hierarchy.put("child_chunk_size", CHILD_CHUNK_SIZE);
        
        return hierarchy;
    }
}