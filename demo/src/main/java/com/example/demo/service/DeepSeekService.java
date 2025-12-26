package com.example.demo.service;


import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.springframework.stereotype.Service;

import com.google.gson.Gson;

@Service
public class DeepSeekService {

    private static String API_KEY;
    private static String API_URL;

    static {
        Properties properties = new Properties();
        try {
            InputStream is = DeepSeekService.class.getResourceAsStream("/config.properties");
            properties.load(is);
            API_KEY = properties.getProperty("key");
            API_URL = properties.getProperty("url");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public String ask(String content) {
        // 创建消息列表
        List<Message> messages = new ArrayList<>();
        messages.add(new Message("user", content));

        // 构建请求体
        ChatRequest requestBody = new ChatRequest(
                "deepseek-chat",  // 模型名称，根据文档调整
                messages,
                0.7,  // temperature
                4096  // max_tokens
        );
        // 发送请求
        String response = sendRequest(requestBody);
        return response;
    }
    public String askWithFormat(String content, String format) {
        // 创建消息列表
        List<Message> messages = new ArrayList<>();
        
        // 系统提示
        messages.add(new Message("system",
        "请用 DeepSeek 官方风格回答：内容简洁、逻辑清晰，并**直接输出 Markdown 源码**（不要转义 HTML 标签，不要加外层代码块）。支持表格、代码块、任务列表等语法。"));
        
        // 添加用户问题
        messages.add(new Message("user", content));
    
        // 构建请求体
        ChatRequest requestBody = new ChatRequest(
                "deepseek-chat",  // 模型名称，根据文档调整
                messages,
                0.7,  // temperature
                4096  // max_tokens
        );
        
        // 发送请求
        String response = sendRequest(requestBody);
        
        // 如果是DeepSeek风格，确保移除所有星号
        if ("deepseek_style".equals(format)) {
            response = response.replace("*", "");
        }
        
        return response;
    }
    /**
     * 生成文本 - 专门用于查询转换等任务
     * @param prompt 提示词
     * @return 生成的文本
     */
    public String generateText(String prompt) {
        // 创建消息列表
        List<Message> messages = new ArrayList<>();
        messages.add(new Message("user", prompt));

        // 构建请求体，使用较低的temperature以获得更稳定的结果
        ChatRequest requestBody = new ChatRequest(
                "deepseek-chat",
                messages,
                0.3,  // 较低的temperature，更稳定的输出
                512   // 较少的token数，适合查询转换任务
        );
        
        // 发送请求
        return sendRequest(requestBody);
    }

    private String sendRequest(ChatRequest requestBody) {
        HttpClient client = HttpClient.newHttpClient();
        Gson gson = new Gson();
        String requestBodyJson = gson.toJson(requestBody);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + API_KEY)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBodyJson))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                ChatResponse chatResponse = gson.fromJson(response.body(), ChatResponse.class);
                return chatResponse.getChoices().get(0).getMessage().getContent();
            } else {
                return "请求失败，状态码: " + response.statusCode() + ", 响应: " + response.body();
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "请求异常: " + e.getMessage();
        }
    }

    // 内部类定义请求/响应结构
    static class Message {
        private String role;
        private String content;

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getContent() {
            return content;
        }
    }

    static class ChatRequest {
        private String model;
        private List<Message> messages;
        private double temperature;
        private int max_tokens;

        public ChatRequest(String model, List<Message> messages, double temperature, int max_tokens) {
            this.model = model;
            this.messages = messages;
            this.temperature = temperature;
            this.max_tokens = max_tokens;
        }
    }

    static class ChatResponse {
        private List<Choice> choices;

        public List<Choice> getChoices() {
            return choices;
        }

        static class Choice {
            private Message message;

            public Message getMessage() {
                return message;
            }
        }
    }
    // 新增内容类型检测方法
    public String detectType(String content) {
        if (content == null) return "text";
        // 简单判断是否为表格
        if (content.contains("|") && content.contains("---")) {
            return "table";
        }
        // 判断是否为代码块
        if (content.trim().startsWith("```") ) {
            return "code";
        }
        // 可扩展更多类型判断
        return "text";
    }
    // 添加一个新方法用于流式请求
    // 检查这个方法是否正确实现
    public void askStream(String content, java.util.function.Consumer<String> onChunk) {
        // 先发送一些测试消息，确认前端能接收
        onChunk.accept("正在思考您的问题...");
        
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 创建消息列表
        List<Message> messages = new ArrayList<>();
        messages.add(new Message("user", content));
    
        // 构建请求体
        ChatRequest requestBody = new ChatRequest(
                "deepseek-chat",  // 模型名称，根据文档调整
                messages,
                0.7,  // temperature
                4096  // max_tokens
        );
        
        // 发送流式请求
        sendStreamRequest(requestBody, onChunk);
    }
    
        private void sendStreamRequest(ChatRequest requestBody, java.util.function.Consumer<String> onChunk) {
            HttpClient client = HttpClient.newHttpClient();
            Gson gson = new Gson();
            String requestBodyJson = gson.toJson(requestBody);
    
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(API_URL))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + API_KEY)
                        .header("Accept", "text/event-stream")  // 指定接收事件流
                        .POST(HttpRequest.BodyPublishers.ofString(requestBodyJson))
                        .build();
    
                client.send(request, HttpResponse.BodyHandlers.ofLines())
                    .body()
                    .forEach(line -> {
                        if (line.startsWith("data: ") && !line.contains("[DONE]")) {
                            String jsonData = line.substring(6);  // 去掉 "data: " 前缀
                            try {
                                ChatResponse chatResponse = gson.fromJson(jsonData, ChatResponse.class);
                                String content = chatResponse.getChoices().get(0).getMessage().getContent();
                                if (content != null && !content.isEmpty()) {
                                    onChunk.accept(content);
                                }
                            } catch (Exception e) {
                              // 忽略解析错误
                            }
                        }
                    });
            } catch (Exception e) {
                e.printStackTrace();
                onChunk.accept("请求异常: " + e.getMessage());
            }
        }
    }
    
