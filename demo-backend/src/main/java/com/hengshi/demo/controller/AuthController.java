package com.hengshi.demo.controller;

import com.hengshi.demo.model.User;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class AuthController {

    private static final List<User> users = List.of(
        new User(1, "admin", "123456", "super"),
        new User(2, "tom", "123456", "user")
    );

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        String name = body.get("name");
        String pwd = body.get("pwd");
        for (User u : users) {
            if (u.name.equals(name) && u.pwd.equals(pwd)) {
                return Map.of("user", u);
            }
        }
        throw new RuntimeException("账号或密码错误");
    }
}