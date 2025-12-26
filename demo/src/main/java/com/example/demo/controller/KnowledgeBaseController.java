package com.example.demo.controller;

import com.example.demo.dto.KnowledgeBaseDTO;
import com.example.demo.entity.KnowledgeBase;
import com.example.demo.entity.User;
import com.example.demo.service.KnowledgeBaseService;
import com.example.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/kb")
@CrossOrigin(origins = "http://localhost:5173")
public class KnowledgeBaseController {
    
    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @Autowired
    private UserService userService;
    
    @PostMapping
    public ResponseEntity<KnowledgeBase> createKnowledgeBase(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody KnowledgeBaseDTO knowledgeBaseDTO) {
        // 从请求头解析登录用户，并作为创建者写入知识库
        User currentUser = userService.requireCurrentUser(authorization);
        KnowledgeBase createdKnowledgeBase = knowledgeBaseService.createKnowledgeBase(knowledgeBaseDTO, currentUser);
        return new ResponseEntity<>(createdKnowledgeBase, HttpStatus.CREATED);
    }
    
    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getAllKnowledgeBases(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        // SUPER 返回全量；普通用户仅返回自己创建的知识库
        User currentUser = userService.requireCurrentUser(authorization);
        List<Map<String, Object>> knowledgeBases = knowledgeBaseService.getKnowledgeBaseListForUser(currentUser);
        return new ResponseEntity<>(knowledgeBases, HttpStatus.OK);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getKnowledgeBaseById(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        User currentUser = userService.requireCurrentUser(authorization);
        // 统一在服务层做权限校验：SUPER 放行；普通用户校验 createdBy
        KnowledgeBase kb = knowledgeBaseService.requireAccessibleKnowledgeBase(id, currentUser);
        return new ResponseEntity<>(Map.of(
                "id", kb.getId(),
                "name", kb.getName(),
                "description", kb.getDescription(),
                "createdAt", kb.getCreatedAt(),
                "updatedAt", kb.getUpdatedAt(),
                "creatorName", kb.getCreatedBy() == null ? null : kb.getCreatedBy().getUsername()
        ), HttpStatus.OK);
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<KnowledgeBase> updateKnowledgeBase(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id,
            @RequestBody KnowledgeBaseDTO knowledgeBaseDTO) {
        User currentUser = userService.requireCurrentUser(authorization);
        KnowledgeBase updated = knowledgeBaseService.updateKnowledgeBase(id, knowledgeBaseDTO, currentUser);
        return new ResponseEntity<>(updated, HttpStatus.OK);
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteKnowledgeBase(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long id) {
        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.deleteKnowledgeBase(id, currentUser);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
