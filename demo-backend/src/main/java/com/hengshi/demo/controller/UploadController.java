package com.hengshi.demo.controller;

import com.hengshi.demo.model.UploadTask;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
public class UploadController {

    private final List<UploadTask> tasks = new ArrayList<>();

    @PostMapping("/upload")
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file) {
        String name = file.getOriginalFilename();
        tasks.add(new UploadTask(name, "解析完成", LocalDateTime.now().toString()));
        return Map.of("message", "上传成功");
    }

    @GetMapping("/tasks")
    public List<UploadTask> tasks() {
        return tasks;
    }
}