package com.example.controller;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.entity.LoginInfo;
import com.example.entity.Result;
import com.example.entity.User;
import com.example.service.UserService;

@RestController
@Slf4j
@RequestMapping("/api")
public class LoginController {
    @Autowired
    private UserService userService;
    @PostMapping("/login")
    public Result login(@RequestBody User user) {
        log.info("用户登录：{}", user);
        LoginInfo loginInfo = userService.login(user);
        if(loginInfo != null) {
            return Result.success(loginInfo);
        }
        return Result.error("用户名或密码错误~");
    }

    @PostMapping("/register")
    public Result register(@RequestBody User user) {
        log.info("用户注册：{}", user);
        boolean result = userService.register(user);
        if(result) {
            return Result.success();
        }
        return Result.error("用户名已存在~");
    }
}
