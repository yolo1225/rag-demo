package com.example.service;

import com.example.entity.KbQueryParam;
import com.example.entity.KnowledgeBase;
import com.example.entity.User;

import java.util.List;
import java.util.Map;

public interface KnowledgeBaseService {
    List<Map<String, Object>> getKnowledgeBaseListForUser(User user, KbQueryParam kbQueryParam);
    void createKnowledge(User user, KnowledgeBase knowledgeBase);
    void deleteKnowledge(User user,String id);
    void updateKnowledge(User user, KnowledgeBase knowledgeBase);
}
