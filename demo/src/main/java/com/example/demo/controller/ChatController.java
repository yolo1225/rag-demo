package com.example.demo.controller;

import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api")  // 确保所有API路径都放在/api下
public class ChatController {

    @GetMapping("/hello")
    public String sayHello() {
        return "Hello, World!";
    }

    @PostMapping("/receive")  // 确保使用@PostMapping注解
    public String receiveText(@RequestBody String text) {

       
        // 这里可以添加逻辑来处理接收到的文本
        
        // 目前只是简单地返回接收到的文本
         System.out.println("接收到的文本: " + text);
        return "接收到的文本: " + text;
    }
}