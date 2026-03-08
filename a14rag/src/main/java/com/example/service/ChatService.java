package com.example.service;

import java.util.List;
import java.util.Map;

public interface ChatService {
    String chat(String question);
    /**
     * 基于知识库的问答
     * @param question 用户问题
     * @param kbId 知识库ID
     * @param topK 返回的topK个结果
     * @param enableQueryTransformation 是否启用查询转换
     * @return 包含回答和检索结果的Map
     */
    Map<String, Object> ragChat(String question, String kbId, int topK, boolean enableQueryTransformation);
//    List<String> expandQuery(String query);
    /**
     * 转换查询
     * @param query 原始查询
     * @return 转换后的查询列表
     */
    List<String> transformQuery(String query);
}
