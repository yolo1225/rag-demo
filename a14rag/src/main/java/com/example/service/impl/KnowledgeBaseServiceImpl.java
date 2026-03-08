package com.example.service.impl;

import com.example.entity.KbQueryParam;
import com.example.entity.KnowledgeBase;
import com.example.entity.User;
import com.example.entity.File;
import com.example.entity.FileChunk;
import com.example.mapper.KnowledgeBaseMapper;
import com.example.mapper.FileMapper;
import com.example.mapper.FileChunkMapper;
import com.example.mapper.VectorStoreMapper;
import com.example.service.KnowledgeBaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {
    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;
    @Autowired
    private FileMapper fileMapper;
    @Autowired
    private FileChunkMapper fileChunkMapper;
    @Autowired
    private VectorStoreMapper vectorStoreMapper;
    @Override
    public List<Map<String, Object>> getKnowledgeBaseListForUser(User user, KbQueryParam kbQueryParam){
        List<KnowledgeBase> knowledgeBases = knowledgeBaseMapper.getKnowledgeBaseListForUser(user,kbQueryParam);
        return knowledgeBases.stream().map(kb->{
            Map<String,Object> item = new HashMap<>();
            item.put("id", kb.getId());
            item.put("name", kb.getName());
            item.put("description", kb.getDescription());
            item.put("createdAt", kb.getCreatedAt());
            item.put("updatedAt", kb.getUpdatedAt());
            item.put("creatorName", kb.getCreatorName());
            return item;
        }).toList();
    }

    @Override
    public void createKnowledge(User user,KnowledgeBase knowledgeBase){
        // 1. 生成 UUID 字符串（标准格式，带横杠）
        if (knowledgeBase.getId() == null || knowledgeBase.getId().isEmpty()) {
            knowledgeBase.setId(UUID.randomUUID().toString()); // e.g., "f8ba03e9-dfcd-4e1a-84c7-293f299403db"
        }
        knowledgeBase.setCreatedAt(LocalDateTime.now());
        knowledgeBase.setUpdatedAt(LocalDateTime.now());
        knowledgeBase.setCreatedBy(user.getId());
        knowledgeBase.setCreatorName(user.getUsername());
        knowledgeBaseMapper.create(knowledgeBase);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteKnowledge(User user, String id){
        try {
            // 检查权限
            KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(id);
            if (kb == null) {
                throw new RuntimeException("知识库不存在");
            }
            if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
                throw new RuntimeException("无权限删除该知识库");
            }

            // 1. 获取知识库中的所有文件
            List<File> files = fileMapper.getFilesByKbId(id, null);

            // 2. 对于每个文件，删除其分块和向量
            for (File file : files) {
                // 获取文件的所有分块
                List<FileChunk> chunks = fileChunkMapper.getChunksByFileId(file.getId());

                // 对于每个分块，删除与之关联的向量
                for (FileChunk chunk : chunks) {
                    vectorStoreMapper.deleteVectorsByChunkId(chunk.getId());
                }

                // 删除文件的所有分块
                fileChunkMapper.deleteChunksByFileId(file.getId());

                // 删除文件本身
                fileMapper.deleteFile(file.getId());
            }

            // 3. 删除知识库本身
            knowledgeBaseMapper.delete(id);
        } catch (Exception e) {
            // 记录错误日志
            throw new RuntimeException("删除知识库失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void updateKnowledge(User user,KnowledgeBase knowledgeBase){
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(knowledgeBase.getId());
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限更新该知识库");
        }
        knowledgeBase.setUpdatedAt(LocalDateTime.now());
        knowledgeBaseMapper.update(knowledgeBase);
    }
}
