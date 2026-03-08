package com.example.service.impl;

import com.example.entity.LoginInfo;
import com.example.entity.User;
import com.example.mapper.UserMapper;
import com.example.service.UserService;
import com.example.utils.JwtUtils;

import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@Service
public class UserServiceImpl implements UserService {
    @Autowired
    private UserMapper userMapper;
    @Override
    public LoginInfo login(User user) {
        User userLogin = userMapper.login(user);
        if(userLogin != null){
            log.info("用户登录成功：{}", userLogin);
            Map<String, Object> map = new HashMap<>();
            map.put("id", userLogin.getId());
            map.put("username", userLogin.getUsername());
            String token = JwtUtils.generateJwt(map);
            return new LoginInfo(userLogin.getId(), userLogin.getUsername(),userLogin.getRole(),token);
        }
        return null;
    }
    /**
     * 从请求头 {@code Authorization} 中解析当前登录用户。
     * <p>
     * 约定格式：{@code Authorization: Bearer <userId>}，其中 {@code userId} 为用户表主键。
     * 解析失败或用户不存在时抛出 401，供 Controller 统一返回“未登录/登录信息无效”。
     */
    @Override
    public User requireCurrentUser(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String jwt = authorizationHeader.trim();
        if (jwt.startsWith("Bearer ")) {
            jwt = jwt.substring(7);
        }
        if (jwt.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        Long userId;
        try {
            var claims = JwtUtils.parseJWT(jwt);
            Object idObj = claims.get("id");
            userId = (long) Math.toIntExact((idObj instanceof Number) ? ((Number) idObj).longValue() : Long.valueOf(String.valueOf(idObj)));
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录信息无效");
        }
        User user=userMapper.findById(userId);
        if(user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录信息无效");
        return user;
    }

    /**
     * 判断是否为超级管理员。
     * <p>
     * 超级管理员可访问/管理所有人的知识库与资源。
     */
    @Override
    public boolean isSuper(User user) {
        if (user == null || user.getRole() == null) {
            return false;
        }
        return "SUPER".equalsIgnoreCase(user.getRole());
    }

    @Override
    public boolean register(User user) {
        // 检查用户名是否已存在
        User existingUser = userMapper.findByUsername(user.getUsername());
        if (existingUser != null) {
            log.info("用户名已存在：{}", user.getUsername());
            return false;
        }

        // 设置默认值
        if (user.getRole() == null) {
            user.setRole("USER");
        }
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());

        // 保存用户
        int result = userMapper.insert(user);
        log.info("用户注册成功：{}", user.getUsername());
        return result > 0;
    }
}
