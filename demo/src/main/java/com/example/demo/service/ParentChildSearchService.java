package com.example.demo.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.KnowledgeBase;
import com.example.demo.repository.DocumentVectorRepository;
import com.example.demo.service.chunking.ParentChildChunkingStrategy;
import com.example.demo.util.VectorUtil;
/**
 * 父子模式搜索服务
 * 实现基于子块检索，父块提供上下文的搜索策略
 */
@Service
public class ParentChildSearchService {


    @Autowired
    private ParentChildChunkingStrategy parentChildChunkingStrategy;
    @Autowired
    private EmbeddingService embeddingService;
    @Autowired
    private DocumentVectorRepository documentVectorRepository;

    /**
     * 父子模式搜索
     * 1. 先用子块进行精确检索
     * 2. 获取匹配子块对应的父块作为上下文
     */
    public List<DocumentVector> searchWithParentContext(String query, 
                                                             KnowledgeBase knowledgeBase, 
                                                             int topK) {
        
        // 1. 在子块中进行向量搜索
        List<DocumentVector> childResults = searchSimilarDocuments(
            query, knowledgeBase, topK * 2, "child" // 只搜索子块
        );
        
        // 2. 根据匹配的子块去检索父块
        Set<DocumentVector> parentSet = new HashSet<>();
        for (DocumentVector child : childResults) {
            // 获取父块，如果该父块已经存在，就不重复添加
            DocumentVector parent = parentChildChunkingStrategy.getParentContext(child);
            if (parent != null && !parentSet.contains(parent)) {
                parentSet.add(parent);
            }
        }

        
        // 3.返回得到的父块
        List<DocumentVector> parentResults = new ArrayList<>();
        for (DocumentVector parent : parentSet) {
            parentResults.add(parent);
        }
        return parentResults;
 
    }
    //将问题向量化，并且只检索与问题向量相似的子块，得到相似度最高的topk个子块
    private List<DocumentVector> searchSimilarDocuments(String query, 
                                                        KnowledgeBase knowledgeBase, 
                                                        int topK, 
                                                        String chunkType) {
        // 1. 对查询文本进行向量化
        float[] queryVector = embeddingService.generateEmbedding(query);
        String querytostring = VectorUtil.convertFloatArrayToString(queryVector);
        // 2. 从数据库中检索与问题相似度接近且chunk_type为child的子块向量
        List<DocumentVector> results = documentVectorRepository.findSimilarVectors(
            knowledgeBase.getId(), querytostring, 2 * topK);
        //去除results中不是chunk_type为child的子块
        results.removeIf(vector -> !vector.getChunkType().equals(chunkType));
       //计算向量相似度排序得到最高的子块
        results.sort((a, b) -> Double.compare(
            VectorUtil.calculateCosineSimilarity(a.getEmbedding(), queryVector),
            VectorUtil.calculateCosineSimilarity(b.getEmbedding(), queryVector)
        ));
        return results.subList(0, Math.min(topK, results.size()));
    }
    
}