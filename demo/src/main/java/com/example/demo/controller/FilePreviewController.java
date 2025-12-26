package com.example.demo.controller;

import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.entity.File;
import com.example.demo.entity.User;
import com.example.demo.service.FileService;
import com.example.demo.service.KnowledgeBaseService;
import com.example.demo.service.UserService;

@RestController
@RequestMapping("/api/preview")
public class FilePreviewController {

    @Autowired
    private FileService fileService;

    @Autowired
    private UserService userService;

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @GetMapping("/{knowledgeBaseId}/{fileId}")
    public ResponseEntity<Resource> previewFile(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long fileId) {

        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);
        
        Optional<File> fileOpt = fileService.getFileByIdAndKnowledgeBaseId(fileId, knowledgeBaseId);
        
        if (fileOpt.isPresent()) {
            File file = fileOpt.get();
            try {
                Path path = Paths.get(file.getFilePath());
                Resource resource = new UrlResource(path.toUri());
                
                if (resource.exists() && resource.isReadable()) {
                    String contentType = "application/octet-stream";
                    String fileName = file.getFileName().toLowerCase();
                    if (fileName.endsWith(".pdf")) {
                        contentType = "application/pdf";
                    } else if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
                        contentType = "image/jpeg";
                    } else if (fileName.endsWith(".png")) {
                        contentType = "image/png";
                    } else if (fileName.endsWith(".txt")) {
                        contentType = "text/plain";
                    } else if (fileName.endsWith(".html")) {
                        contentType = "text/html";
                    }
                    
                    // 对于预览，我们通常希望是内联显示，但对于未知类型，可能是附件下载
                    // 我们将对浏览器支持的类型使用内联，否则让浏览器决定或下载
                    
                    return ResponseEntity.ok()
                            .contentType(MediaType.parseMediaType(contentType))
                            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getFileName() + "\"")
                            .body(resource);
                }
            } catch (MalformedURLException e) {
                // 记录错误
            }
        }
        
        return ResponseEntity.notFound().build();
    }

    /**
     * 文本预览：无论原始文件类型如何，都尽量提取为纯文本返回
     * 适用于在前端以滚动文本方式预览，避免浏览器触发下载
     */
    @GetMapping("/text/{knowledgeBaseId}/{fileId}")
    public ResponseEntity<String> previewFileAsText(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long knowledgeBaseId,
            @PathVariable Long fileId) {

        User currentUser = userService.requireCurrentUser(authorization);
        knowledgeBaseService.requireAccessibleKnowledgeBase(knowledgeBaseId, currentUser);

        Optional<File> fileOpt = fileService.getFileByIdAndKnowledgeBaseId(fileId, knowledgeBaseId);
        if (fileOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        File file = fileOpt.get();
        Path path = Paths.get(file.getFilePath());

        if (!Files.exists(path) || !Files.isReadable(path)) {
            return ResponseEntity.notFound().build();
        }

        try {
            Tika tika = new Tika();
            String content = tika.parseToString(path.toFile());
            if (content == null) {
                content = "";
            }
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(content);
        } catch (TikaException e) {
            // Tika解析失败时，尝试按文本文件读取
            try {
                String content = Files.readString(path);
                return ResponseEntity.ok()
                        .contentType(MediaType.TEXT_PLAIN)
                        .body(content);
            } catch (Exception ex) {
                return ResponseEntity.internalServerError()
                        .body("无法提取文件内容");
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body("预览文件失败");
        }
    }
}
