package com.example.demo.service;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.entity.KnowledgeBase;
import com.example.demo.repository.DocumentVectorRepository;
import com.example.demo.repository.FileRepository;
import com.example.demo.repository.KnowledgeBaseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DocumentSegmentService {

    @Autowired
    private DocumentVectorRepository documentVectorRepository;

    @Autowired
    private FileRepository fileRepository;

    @Autowired
    private KnowledgeBaseRepository knowledgeBaseRepository;

    /**
     * 获取文件的分段列表
     */
    public Map<String, Object> getFileSegments(Long knowledgeBaseId, Long fileId, int page, int size, String search, String chunkType) {
        // 验证知识库和文件是否存在且关联正确
        KnowledgeBase knowledgeBase = knowledgeBaseRepository.findById(knowledgeBaseId).orElse(null);
        if (knowledgeBase == null) {
            throw new RuntimeException("知识库不存在");
        }

        File file = fileRepository.findById(fileId).orElse(null);
        if (file == null) {
            throw new RuntimeException("文件不存在");
        }

        // 验证文件是否属于该知识库
        if (!file.getKnowledgeBase().getId().equals(knowledgeBaseId)) {
            throw new RuntimeException("文件不属于该知识库");
        }

        // 获取分段列表
        List<DocumentVector> segments;
        if (search != null && !search.trim().isEmpty()) {
            // 如果有关键词搜索，使用模糊查询
            segments = documentVectorRepository.findByFileId(fileId).stream()
                    .filter(segment -> segment.getContent() != null
                    && segment.getContent().toLowerCase().contains(search.toLowerCase()))
                    .collect(Collectors.toList());
        } else {
            // 否则获取全部分段
            segments = documentVectorRepository.findByFileId(fileId);
        }

        // 如果指定了分块类型，进行过滤
        if (chunkType != null && !chunkType.isEmpty()) {
            segments = segments.stream()
                    .filter(segment -> chunkType.equals(segment.getChunkType()))
                    .collect(Collectors.toList());
        }

        // 手动分页
        int total = segments.size();
        int start = page * size;
        int end = Math.min(start + size, total);

        List<DocumentVector> pageContent;
        if (start >= total) {
            pageContent = List.of(); // 返回空列表
        } else {
            pageContent = segments.subList(start, end);
        }

        // 转换为DTO格式
        List<Map<String, Object>> segmentDTOs = pageContent.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

        // 构建返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("data", segmentDTOs);
        result.put("total", total);
        result.put("page", page);
        result.put("size", size);
        result.put("totalPages", (int) Math.ceil((double) total / size));

        // 添加文件信息
        Map<String, Object> fileInfo = new HashMap<>();
        fileInfo.put("id", file.getId());
        fileInfo.put("name", file.getFileName());
        fileInfo.put("chunkingMethod", file.getChunkingMethod());
        result.put("file", fileInfo);

        return result;
    }

    /**
     * 获取单个分段详情
     */
    public DocumentVector getSegmentById(Long knowledgeBaseId, Long fileId, Long segmentId) {
        DocumentVector segment = documentVectorRepository.findById(segmentId).orElse(null);
        if (segment == null) {
            return null;
        }

        // 验证分段是否属于指定的文件和知识库
        if (!segment.getFile().getId().equals(fileId)
                || !segment.getKnowledgeBase().getId().equals(knowledgeBaseId)) {
            return null;
        }

        return segment;
    }

    /**
     * 删除分段
     */
    public boolean deleteSegment(Long knowledgeBaseId, Long fileId, Long segmentId) {
        DocumentVector segment = getSegmentById(knowledgeBaseId, fileId, segmentId);
        if (segment == null) {
            return false;
        }

        try {
            documentVectorRepository.delete(segment);
            return true;
        } catch (Exception e) {
            throw new RuntimeException("删除分段失败: " + e.getMessage(), e);
        }
    }

    /**
     * 获取文件的所有分块（不分页）
     */
    public List<DocumentVector> getAllSegmentsByFileId(Long fileId) {
        return documentVectorRepository.findByFileId(fileId);
    }

    /**
     * 将DocumentVector转换为DTO对象
     */
    private Map<String, Object> convertToDTO(DocumentVector segment) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", segment.getId());
        dto.put("content", segment.getContent());
        dto.put("createdAt", segment.getCreatedAt());

        // 计算内容长度（字符数）
        if (segment.getContent() != null) {
            dto.put("contentLength", segment.getContent().length());
            // 计算词数（简单按空格分割）
            String[] words = segment.getContent().trim().split("\\s+");
            dto.put("wordCount", words.length > 0 && !words[0].isEmpty() ? words.length : 0);
        } else {
            dto.put("contentLength", 0);
            dto.put("wordCount", 0);
        }

        // 添加父子模式相关字段
        dto.put("chunkType", segment.getChunkType());
        dto.put("chunkLevel", segment.getChunkLevel());
        dto.put("positionStart", segment.getPositionStart());
        dto.put("positionEnd", segment.getPositionEnd());
        
        // 添加父块ID（如果是子块）
        if (segment.getParent() != null) {
            dto.put("parentId", segment.getParent().getId());
            
            // 添加父块基本信息
            Map<String, Object> parentInfo = new HashMap<>();
            parentInfo.put("id", segment.getParent().getId());
            parentInfo.put("content", segment.getParent().getContent());
            parentInfo.put("chunkType", segment.getParent().getChunkType());
            dto.put("parent", parentInfo);
        }
        
        // 添加子块列表（如果是父块）
        if (segment.getChildren() != null && !segment.getChildren().isEmpty()) {
            List<Map<String, Object>> childrenInfo = segment.getChildren().stream()
                .map(child -> {
                    Map<String, Object> childInfo = new HashMap<>();
                    childInfo.put("id", child.getId());
                    childInfo.put("content", child.getContent());
                    childInfo.put("chunkType", child.getChunkType());
                    childInfo.put("createdAt", child.getCreatedAt());
                    
                    if (child.getContent() != null) {
                        childInfo.put("contentLength", child.getContent().length());
                        String[] words = child.getContent().trim().split("\\s+");
                        childInfo.put("wordCount", words.length > 0 && !words[0].isEmpty() ? words.length : 0);
                    } else {
                        childInfo.put("contentLength", 0);
                        childInfo.put("wordCount", 0);
                    }
                    
                    return childInfo;
                })
                .collect(Collectors.toList());
            dto.put("children", childrenInfo);
            dto.put("childCount", childrenInfo.size());
        }
        
        // 添加文件信息
        if (segment.getFile() != null) {
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("id", segment.getFile().getId());
            fileInfo.put("name", segment.getFile().getFileName());
            dto.put("file", fileInfo);
        }
        
        // 添加知识库信息
        if (segment.getKnowledgeBase() != null) {
            Map<String, Object> kbInfo = new HashMap<>();
            kbInfo.put("id", segment.getKnowledgeBase().getId());
            kbInfo.put("name", segment.getKnowledgeBase().getName());
            dto.put("knowledgeBase", kbInfo);
        }
        
        // 添加元数据
        if (segment.getMetadata() != null) {
            dto.put("metadata", segment.getMetadata());
        }

        return dto;
    }
}
