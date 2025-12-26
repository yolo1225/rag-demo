package com.example.demo.config;

import com.example.demo.entity.KnowledgeBase;
import com.example.demo.entity.User;
import com.example.demo.repository.KnowledgeBaseRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Configuration
public class AdminUserInitializer {
    
    private final UserRepository userRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;

    public AdminUserInitializer(UserRepository userRepository, KnowledgeBaseRepository knowledgeBaseRepository) {
        this.userRepository = userRepository;
        this.knowledgeBaseRepository = knowledgeBaseRepository;
    }
    
    @Bean
    public CommandLineRunner initAdminUser() {
        return args -> {
            // 系统启动初始化：
            // 1) 确保存在 admin 超级管理员账号（用于管理全局资源）
            // 2) 将历史遗留的“无创建者”知识库归属到 admin，避免后续权限校验失败
            User admin = userRepository.findByUsername("admin").orElse(null);
            if (admin == null) {
                admin = new User();
                admin.setUsername("admin");
                admin.setPassword(encryptPassword("123456"));
                admin.setRole("SUPER");
                admin = userRepository.save(admin);
                System.out.println("管理员账号已创建: admin / 123456");
            } else if (admin.getRole() == null || !"SUPER".equalsIgnoreCase(admin.getRole())) {
                // 若 admin 曾以普通用户存在，自动修正为 SUPER，保证能查看所有知识库
                admin.setRole("SUPER");
                admin = userRepository.save(admin);
            }

            List<KnowledgeBase> legacyKnowledgeBases = knowledgeBaseRepository.findByCreatedByIsNull();
            if (!legacyKnowledgeBases.isEmpty()) {
                for (KnowledgeBase kb : legacyKnowledgeBases) {
                    kb.setCreatedBy(admin);
                }
                knowledgeBaseRepository.saveAll(legacyKnowledgeBases);
            }
        };
    }
    
    // 简单的MD5加密
    private String encryptPassword(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(password.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 encryption failed", e);
        }
    }
}
