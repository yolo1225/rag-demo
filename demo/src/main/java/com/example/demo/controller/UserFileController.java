package com.example.demo.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "http://localhost:5173")
public class UserFileController {

    private static final File FILE = new File("src/main/resources/users.json");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /* 项目启动时执行：确保至少有一个超管 */
    @PostConstruct
    public void init() throws IOException {
        if (!FILE.exists() || FILE.length() == 0) {
            List<Map<String, Object>> defaultList = List.of(
                    Map.of("id", 1, "name", "admin", "pwd", "123456", "role", "super")
            );
            // 自动创建文件并写入
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(FILE, defaultList);
        }
    }

    /* 查全部 */
    @GetMapping
    public List<Map<String, Object>> list() throws IOException {
        return MAPPER.readValue(FILE, new TypeReference<List<Map<String, Object>>>() {});
    }

    /* 改角色（超管） */
    @PutMapping("/{id}")
    public void updateRole(@PathVariable Integer id,
                           @RequestBody Map<String, String> body) throws IOException {
        List<Map<String, Object>> users = list();
        for (Map<String, Object> u : users) {
            if (id.equals(u.get("id"))) {
                u.put("role", body.get("role"));
                break;
            }
        }
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(FILE, users);
    }
}