package com.example.demo.controller;

import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.entity.KnowledgeBase;
import com.example.demo.entity.User;
import com.example.demo.service.DocumentSegmentService;
import com.example.demo.service.KnowledgeBaseService;
import com.example.demo.service.UserService;
import com.example.demo.repository.KnowledgeBaseRepository;
import com.example.demo.repository.FileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.example.demo.service.chunking.*;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;

@RestController
@RequestMapping("/api/knowledge-base/{knowledgeBaseId}/files/{fileId}/segments")
@CrossOrigin(origins = "http://localhost:5173")
public class DocumentSegmentController {

    @Autowired
    private DocumentSegmentService documentSegmentService;

    @Autowired
    private ParentChildChunkingStrategy parentChildChunkingStrategy;

    @Autowired
    private UserService userService;

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @Autowired
    private KnowledgeBaseRepository knowledgeBaseRepository;

    @Autowired
    private FileRepository fileRepository;

    /**
     * 获取文件的分段列表
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getFileSegments(
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long fileId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String chunkType) {
        
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            Map<String, Object> result = documentSegmentService.getFileSegments(
                knowledgeBaseId, fileId, page, size, search, chunkType);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "获取分段列表失败: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * 获取单个分段详情
     */
    @GetMapping("/{segmentId}")
    public ResponseEntity<Map<String, Object>> getSegmentDetail(
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long fileId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long segmentId) {
        
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            DocumentVector segment = documentSegmentService.getSegmentById(
                knowledgeBaseId, fileId, segmentId);
            
            if (segment == null) {
                Map<String, Object> error = new HashMap<>();
                error.put("success", false);
                error.put("message", "分段不存在");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
            }

            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("data", convertToDTO(segment));
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "获取分段详情失败: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * 删除分段
     */
    @DeleteMapping("/{segmentId}")
    public ResponseEntity<Map<String, Object>> deleteSegment(
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long fileId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long segmentId) {
        
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            boolean deleted = documentSegmentService.deleteSegment(
                knowledgeBaseId, fileId, segmentId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("success", deleted);
            result.put("message", deleted ? "分段删除成功" : "分段不存在或删除失败");
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "删除分段失败: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    /**
     * 将DocumentVector转换为DTO对象
     */
    private Map<String, Object> convertToDTO(DocumentVector segment) {
        Map<String, Object> dto = new HashMap<>();
        
        if (segment == null) {
            return dto;
        }
        
        dto.put("id", segment.getId());
        dto.put("content", segment.getContent() != null ? segment.getContent() : "");
        dto.put("createdAt", segment.getCreatedAt());
        
        // 添加父子模式字段
        dto.put("chunkType", segment.getChunkType());
        dto.put("chunkLevel", segment.getChunkLevel());
        dto.put("positionStart", segment.getPositionStart());
        dto.put("positionEnd", segment.getPositionEnd());
        
        // 添加文件信息（如果存在）
        if (segment.getFile() != null) {
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("id", segment.getFile().getId());
            fileInfo.put("name", segment.getFile().getFileName());
            dto.put("file", fileInfo);
        }
        
        // 添加知识库信息（如果存在）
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

    /**
     * 获取文档的父子层次结构
     * 展示父块和对应的子块关系
     */
    @GetMapping("/hierarchy")
    public ResponseEntity<?> getDocumentHierarchy(@PathVariable Long knowledgeBaseId,
                                                  @RequestHeader(value = "Authorization", required = false) String authorization,
                                                  @PathVariable Long fileId) {
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            // 验证知识库和文件是否存在且关联正确
            KnowledgeBase knowledgeBase = knowledgeBaseRepository.findById(knowledgeBaseId).orElse(null);
            if (knowledgeBase == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "知识库不存在"));
            }

            File file = fileRepository.findById(fileId).orElse(null);
            if (file == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "文件不存在"));
            }

            // 验证文件是否属于该知识库
            if (!file.getKnowledgeBase().getId().equals(knowledgeBaseId)) {
                return ResponseEntity.badRequest().body(Map.of("error", "文件不属于该知识库"));
            }

            // 获取文档层次结构
            Map<String, Object> hierarchy = parentChildChunkingStrategy.getDocumentHierarchy(fileId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("data", hierarchy);
            response.put("fileName", file.getFileName());
            response.put("fileId", fileId);
            response.put("knowledgeBaseId", knowledgeBaseId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "获取文档层次结构失败: " + e.getMessage()));
        }
    }

    /**
     * 获取指定分段的详细信息（包括父子关系）
     */
    @GetMapping("/{segmentId}/relations")
    public ResponseEntity<?> getSegmentRelations(@PathVariable Long knowledgeBaseId,
                                                 @PathVariable Long fileId,
                                                 @RequestHeader(value = "Authorization", required = false) String authorization,
                                                 @PathVariable Long segmentId) {
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            DocumentVector segment = documentSegmentService.getSegmentById(knowledgeBaseId, fileId, segmentId);
            if (segment == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "分段不存在"));
            }

            Map<String, Object> relations = new HashMap<>();
            relations.put("segment", segment);
            relations.put("chunkType", segment.getChunkType());
            relations.put("chunkLevel", segment.getChunkLevel());
            
            // 如果是子块，提供父块信息
            if ("child".equals(segment.getChunkType()) && segment.getParent() != null) {
                DocumentVector parent = segment.getParent();
                Map<String, Object> parentInfo = new HashMap<>();
                parentInfo.put("id", parent.getId());
                parentInfo.put("content", parent.getContent());
                parentInfo.put("metadata", parent.getMetadata());
                relations.put("parent", parentInfo);
            }
            
            // 如果是父块，提供子块列表
            if ("parent".equals(segment.getChunkType()) && segment.getChildren() != null) {
                List<Map<String, Object>> childrenInfo = new ArrayList<>();
                for (DocumentVector child : segment.getChildren()) {
                    Map<String, Object> childInfo = new HashMap<>();
                    childInfo.put("id", child.getId());
                    childInfo.put("content", child.getContent());
                    childInfo.put("metadata", child.getMetadata());
                    childInfo.put("positionStart", child.getPositionStart());
                    childInfo.put("positionEnd", child.getPositionEnd());
                    childrenInfo.add(childInfo);
                }
                relations.put("children", childrenInfo);
                relations.put("childCount", childrenInfo.size());
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("data", relations);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "获取分段关系失败: " + e.getMessage()));
        }
    }

    /**
     * 获取父子层级结构数据 - 专门为前端父子模式展示设计
     */
    @GetMapping("/parent-child-structure")
    public ResponseEntity<?> getParentChildStructure(@PathVariable Long knowledgeBaseId,
                                                    @RequestHeader(value = "Authorization", required = false) String authorization,
                                                    @PathVariable Long fileId) {
        try {
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            // 验证知识库和文件是否存在且关联正确
            KnowledgeBase knowledgeBase = knowledgeBaseRepository.findById(knowledgeBaseId).orElse(null);
            if (knowledgeBase == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "知识库不存在"));
            }

            File file = fileRepository.findById(fileId).orElse(null);
            if (file == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "文件不存在"));
            }

            // 验证文件是否属于该知识库
            if (!file.getKnowledgeBase().getId().equals(knowledgeBaseId)) {
                return ResponseEntity.badRequest().body(Map.of("error", "文件不属于该知识库"));
            }

            // 获取该文件的所有分块
            List<DocumentVector> allSegments = documentSegmentService.getAllSegmentsByFileId(fileId);
            
            // 构建父子结构
            List<Map<String, Object>> parentBlocks = new ArrayList<>();
            
            for (DocumentVector segment : allSegments) {
                if ("parent".equals(segment.getChunkType())) {
                    Map<String, Object> parentInfo = convertToDTO(segment);
                    
                    // 获取该父块的所有子块
                    List<Map<String, Object>> childrenList = new ArrayList<>();
                    if (segment.getChildren() != null) {
                        for (DocumentVector child : segment.getChildren()) {
                            childrenList.add(convertToDTO(child));
                        }
                    }
                    
                    parentInfo.put("children", childrenList);
                    parentInfo.put("childCount", childrenList.size());
                    parentBlocks.add(parentInfo);
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("data", parentBlocks);
            response.put("fileName", file.getFileName());
            response.put("fileId", fileId);
            response.put("knowledgeBaseId", knowledgeBaseId);
            response.put("totalParents", parentBlocks.size());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "获取父子层级结构失败: " + e.getMessage()));
        }
    }
}
