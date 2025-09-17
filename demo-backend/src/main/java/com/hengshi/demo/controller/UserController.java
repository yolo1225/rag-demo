package com.hengshi.demo.controller;

import com.hengshi.demo.model.User;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class UserController {

    private static final List<User> users = List.of(
        new User(1, "admin", "123456", "super"),
        new User(2, "tom", "123456", "user")
    );

    @GetMapping("/users")
    public List<User> users() {
        return users;
    }
}