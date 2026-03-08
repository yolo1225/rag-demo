package com.example.demo.service;

import com.example.demo.dto.KnowledgeBaseDTO;
import com.example.demo.entity.KnowledgeBase;
import com.example.demo.entity.User;
import com.example.demo.repository.KnowledgeBaseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
public class KnowledgeBaseService {
    
    @Autowired
    private KnowledgeBaseRepository knowledgeBaseRepository;

    /**
     * 获取并校验当前用户是否有权限访问指定知识库。
     * <p>
     * 规则：
     * <ul>
     *   <li>未登录：401</li>
     *   <li>SUPER：可访问任意知识库</li>
     *   <li>普通用户：仅可访问自己创建的知识库</li>
     * </ul>
     */
    public KnowledgeBase requireAccessibleKnowledgeBase(Long knowledgeBaseId, User currentUser) {
        KnowledgeBase kb = knowledgeBaseRepository.findByIdWithCreator(knowledgeBaseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "知识库不存在"));
        if (currentUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        if ("SUPER".equalsIgnoreCase(currentUser.getRole())) {
            return kb;
        }
        Long ownerId = kb.getCreatedBy() == null ? null : kb.getCreatedBy().getId();
        if (ownerId == null || !ownerId.equals(currentUser.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权限访问该知识库");
        }
        return kb;
    }

    @Transactional
    public KnowledgeBase createKnowledgeBase(KnowledgeBaseDTO knowledgeBaseDTO, User createdBy) {
        if (createdBy == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        KnowledgeBase knowledgeBase = new KnowledgeBase();
        knowledgeBase.setName(knowledgeBaseDTO.getName());
        knowledgeBase.setDescription(knowledgeBaseDTO.getDescription());
        knowledgeBase.setCreatedBy(createdBy);
        return knowledgeBaseRepository.save(knowledgeBase);
    }
    
    @Transactional(readOnly = true)
    public List<KnowledgeBase> getAllKnowledgeBasesForUser(User currentUser) {
        if (currentUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        // SUPER 看到全量知识库；普通用户仅看到自己创建的知识库
        if ("SUPER".equalsIgnoreCase(currentUser.getRole())) {
            return knowledgeBaseRepository.findAllWithCreator();
        }
        return knowledgeBaseRepository.findAllByCreatedByIdWithCreator(currentUser.getId());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getKnowledgeBaseListForUser(User currentUser) {
        List<KnowledgeBase> knowledgeBases = getAllKnowledgeBasesForUser(currentUser);
        // 返回给前端的轻量结构，避免直接暴露实体（并规避懒加载/循环引用）
        return knowledgeBases.stream().map(kb -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", kb.getId());
            item.put("name", kb.getName());
            item.put("description", kb.getDescription());
            item.put("createdAt", kb.getCreatedAt());
            item.put("updatedAt", kb.getUpdatedAt());
            item.put("creatorName", kb.getCreatedBy() == null ? null : kb.getCreatedBy().getUsername());
            return item;
        }).toList();
    }
    
    @Transactional
    public KnowledgeBase updateKnowledgeBase(Long id, KnowledgeBaseDTO knowledgeBaseDTO, User currentUser) {
        KnowledgeBase knowledgeBase = requireAccessibleKnowledgeBase(id, currentUser);
        knowledgeBase.setName(knowledgeBaseDTO.getName());
        knowledgeBase.setDescription(knowledgeBaseDTO.getDescription());
        return knowledgeBaseRepository.save(knowledgeBase);
    }
    
    @Transactional
    public void deleteKnowledgeBase(Long id, User currentUser) {
        KnowledgeBase knowledgeBase = requireAccessibleKnowledgeBase(id, currentUser);
        knowledgeBaseRepository.delete(knowledgeBase);
    }
}
