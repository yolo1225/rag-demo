package com.example.demo.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.service.UserService;

import com.example.demo.entity.User;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class LoginController {

   private final UserService userService;

    public LoginController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/login")
    public Map<String, String> login(@RequestBody Map<String, String> body) {
        String name = body.get("name");
        String pwd  = body.get("pwd");

        // 验证用户账号密码
        if(!userService.verifyUser(name, pwd)){
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        // 返回前端用户信息
        User user = userService.login(name, pwd);
        return Map.of(
                "id",   user.getId().toString(),
                "name", user.getUsername(),
                "role", user.getRole()
        );
        
    }
    @PostMapping("/register")
    public Map<String, String> register(@RequestBody Map<String, String> body) {
        String name = body.get("name");
        String pwd  = body.get("pwd");
        // 验证用户名是否已存在
        if(userService.existsByUsername(name)){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名已存在");
        }
        // 用户名和密码不能为空
        if(name == null || name.isEmpty() || pwd == null || pwd.isEmpty()){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名和密码不能为空");
        }
        // 用户名长度在3-50个字符之间
        if(name.length() < 3 || name.length() > 500){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户名长度必须在3-50个字符之间");
        }
        // 密码长度在6-50个字符之间
        if(pwd.length() < 6 || pwd.length() > 500){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码长度必须在6-50个字符之间");
        }
        // 注册用户
        User user = userService.register(name, pwd);
        return Map.of(
                "id",   user.getId().toString(),
                "name", user.getUsername(),
                "role", user.getRole()
        );
    }
}
