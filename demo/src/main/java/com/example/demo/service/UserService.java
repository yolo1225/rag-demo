package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.example.demo.repository.UserRepository;
import com.example.demo.entity.User;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Service
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * 从请求头 {@code Authorization} 中解析当前登录用户。
     * <p>
     * 约定格式：{@code Authorization: Bearer <userId>}，其中 {@code userId} 为用户表主键。
     * 解析失败或用户不存在时抛出 401，供 Controller 统一返回“未登录/登录信息无效”。
     */
    public User requireCurrentUser(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String prefix = "Bearer ";
        if (!authorizationHeader.startsWith(prefix)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String raw = authorizationHeader.substring(prefix.length()).trim();
        if (raw.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        Long userId;
        try {
            userId = Long.valueOf(raw);
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录信息无效");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录信息无效"));
    }

    /**
     * 判断是否为超级管理员。
     * <p>
     * 超级管理员可访问/管理所有人的知识库与资源。
     */
    public boolean isSuper(User user) {
        if (user == null || user.getRole() == null) {
            return false;
        }
        return "SUPER".equalsIgnoreCase(user.getRole());
    }

    public User register(String username, String password){
        if(userRepository.existsByUsername(username)){
            throw new IllegalArgumentException("Username already exists");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(encryptPassword(password));
        user.setRole("USER");
        return userRepository.save(user);
    }

    public User login(String username, String password){
        User user = userRepository.findByUsername(username).orElse(null);
        if(user == null){
            throw new IllegalArgumentException("User not found");
        }
        if(!encryptPassword(password).equals(user.getPassword())){
            throw new IllegalArgumentException("Incorrect password");
        }
        return user;
    }
    // 验证用户账号密码
    public boolean verifyUser(String username, String password) { 
        return userRepository.existsByUsername(username) && 
               encryptPassword(password).equals(userRepository.findByUsername(username).get().getPassword());
    }
    // 检查用户名是否已存在
    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(username);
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
