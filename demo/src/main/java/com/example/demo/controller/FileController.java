package com.example.demo.controller;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.entity.File;
import com.example.demo.entity.User;
import com.example.demo.service.FileService;
import com.example.demo.service.KnowledgeBaseService;
import com.example.demo.service.UserService;
@RestController
@RequestMapping("/api/knowledge-base/{knowledgeBaseId}/files")
public class FileController {

    @Autowired
    private FileService fileService;

    @Autowired
    private UserService userService;

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @PostMapping
    public ResponseEntity<File> uploadFile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "tempFileId", required = false) String tempFileId,
            @RequestParam(value = "chunkingMethod", required = false, defaultValue = "RECURSIVE") String chunkingMethod) {
        try {
            // 上传属于“写操作”：必须校验登录态与知识库访问权限
            User currentUser = userService.requireCurrentUser(authorization);
            knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
            return fileService.uploadFile(knowledgeBaseId, file, tempFileId, chunkingMethod)
                    .map(savedFile -> {
                        return new ResponseEntity<>(savedFile, HttpStatus.CREATED);
                    })
                    .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
        } catch (IOException e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getFilesByKnowledgeBaseId(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId) {
        // 文件列表属于“读操作”：仍需按知识库权限隔离
        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
        List<File> files = fileService.getFilesByKnowledgeBaseId(knowledgeBaseId);

        // 转换为前端期望的轻量结构，避免实体序列化导致循环引用/懒加载问题
        List<Map<String, Object>> result = files.stream().map(file -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", file.getId());
            map.put("name", file.getFileName());
            map.put("status", "已上传"); // 或者根据实际状态设置
            map.put("time", file.getCreatedAt() == null ? null : file.getCreatedAt().toString());
            map.put("chunkingMethod", file.getChunkingMethod());
            return map;
        }).collect(Collectors.toList());

        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    @GetMapping("/{id}")
    public ResponseEntity<File> getFileById(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long id) {
        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
        return fileService.getFileByIdAndKnowledgeBaseId(id, knowledgeBaseId)
                .map(file -> new ResponseEntity<>(file, HttpStatus.OK))
                .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long id) {
        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
        // 使用派生查询（按 fileId + kbId）校验归属关系，避免懒加载异常
        boolean belongsToKnowledgeBase = fileService
                .getFileByIdAndKnowledgeBaseId(id, knowledgeBaseId)
                .isPresent();

        if (!belongsToKnowledgeBase) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        boolean deleted = fileService.deleteFile(id);
        return deleted
                ? new ResponseEntity<>(HttpStatus.NO_CONTENT)
                : new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }

    // 重命名文件：校验权限 + 校验文件归属 + 更新文件名
    @PutMapping("/{id}")
    public ResponseEntity<File> renameFile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long id,
            @RequestBody Map<String, String> payload) {

        String newName = payload.get("name");
        if (newName == null || newName.trim().isEmpty()) {
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        }

        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);

        // 先检查文件是否属于指定的知识库
        boolean belongsToKnowledgeBase = fileService.getFileByIdAndKnowledgeBaseId(id, knowledgeBaseId)
                .isPresent();

        if (!belongsToKnowledgeBase) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return fileService.renameFile(id, newName)
                .map(file -> new ResponseEntity<>(file, HttpStatus.OK))
                .orElse(new ResponseEntity<>(HttpStatus.NOT_FOUND));
    }
}
