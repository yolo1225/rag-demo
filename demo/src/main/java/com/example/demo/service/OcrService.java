package com.example.demo.service;

import java.io.InputStream;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

import org.springframework.stereotype.Service;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

@Service
public class OcrService {

    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(30))
            .build();
    private static final Gson gson = new Gson();
    private static final String ALIYUN_API_KEY;
    private static final String ALIYUN_OCR_URL;
    private static final String ALIYUN_OCR_MODEL;

    static {
        Properties properties = new Properties();
        try {
            InputStream is = OcrService.class.getResourceAsStream("/config.properties");
            properties.load(is);
            ALIYUN_API_KEY = properties.getProperty("aliyun_api_key");
            ALIYUN_OCR_URL = properties.getProperty("aliyun_ocr_url");
            ALIYUN_OCR_MODEL = properties.getProperty("aliyun_ocr_model", "qwen-vl-ocr");
            if (ALIYUN_API_KEY == null || ALIYUN_OCR_URL == null) {
                throw new RuntimeException("阿里云OCR配置缺失：请在config.properties设置 aliyun_api_key 与 aliyun_ocr_url");
            }
        } catch (Exception e) {
            throw new RuntimeException("加载OCR配置失败", e);
        }
    }

    /**
     * 对图像字节做OCR，返回纯文本。 与 FileService 集成：用于向量化图像中的文字内容。
     */
    public String ocrImageToText(byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length == 0) {
            return null;
        }

        // 将图像转换为Base64，并作为 data URL 传递，兼容阿里云的 OpenAI 兼容模式
        String base64Image = Base64.getEncoder().encodeToString(imageBytes);
        String dataUrl = "data:image/png;base64," + base64Image;

        // 根据URL选择请求格式：兼容模式（chat/completions）或原生多模态（aigc/multimodal）
        boolean isCompatibleMode = ALIYUN_OCR_URL.contains("/compatible-mode/");

        try {
            HttpRequest request;
            if (isCompatibleMode) {
                // 兼容模式：OpenAI chat/completions 风格
                Map<String, Object> body = new HashMap<>();
                body.put("model", ALIYUN_OCR_MODEL);

                List<Map<String, Object>> messages = new ArrayList<>();
                Map<String, Object> userMsg = new HashMap<>();
                userMsg.put("role", "user");

                List<Map<String, Object>> content = new ArrayList<>();
                Map<String, Object> prompt = new HashMap<>();
                prompt.put("type", "text");
                prompt.put("text", "请严格、完整地提取图片中的文字，保留原有换行与空格，不要补充或润色。");

                Map<String, Object> imageObj = new HashMap<>();
                imageObj.put("type", "image_url");
                Map<String, Object> imageUrlObj = new HashMap<>();
                imageUrlObj.put("url", dataUrl);
                imageObj.put("image_url", imageUrlObj);

                content.add(prompt);
                content.add(imageObj);

                userMsg.put("content", content);
                messages.add(userMsg);

                body.put("messages", messages);
                body.put("temperature", 0);

                String json = gson.toJson(body);

                request = HttpRequest.newBuilder()
                        .uri(URI.create(ALIYUN_OCR_URL))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + ALIYUN_API_KEY)
                        .timeout(java.time.Duration.ofSeconds(30000))
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build();
            } else {
                // 原生多模态接口：aigc/multimodal 风格
                Map<String, Object> body = new HashMap<>();
                body.put("model", ALIYUN_OCR_MODEL);

                Map<String, Object> input = new HashMap<>();
                List<Map<String, Object>> messages = new ArrayList<>();

                Map<String, Object> msg = new HashMap<>();
                msg.put("role", "user");

                List<Map<String, Object>> content = new ArrayList<>();
                Map<String, Object> textItem = new HashMap<>();
                textItem.put("type", "text");
                textItem.put("text", "请严格、完整地提取图片中的文字，保留原有换行与空格，不要补充或润色。");

                Map<String, Object> imageItem = new HashMap<>();
                imageItem.put("type", "image_url");
                imageItem.put("image", base64Image);

                content.add(textItem);
                content.add(imageItem);
                msg.put("content", content);

                messages.add(msg);
                input.put("messages", messages);
                body.put("input", input);

                String json = gson.toJson(body);

                request = HttpRequest.newBuilder()
                        .uri(URI.create(ALIYUN_OCR_URL))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + ALIYUN_API_KEY)
                        .timeout(java.time.Duration.ofSeconds(30000))
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build();
            }

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            String resp = response.body();

            if (status == 200) {
                // 尝试解析兼容模式（OpenAI风格）："choices[0].message.content"
                String text = tryParseOpenAICompat(resp);
                if (text != null && !text.isBlank()) {
                    return text.trim();
                }
                // 尝试解析原生多模态："output.choices[0].message.content[*].text"
                text = tryParseMultimodal(resp);
                if (text != null && !text.isBlank()) {
                    return text.trim();
                }
                // 返回原文以便排查
                System.err.println("未能解析OCR响应，原始响应: " + resp);
                return null;
            } else {
                System.err.println("OCR请求失败，状态码: " + status + ", 响应: " + resp);
                return null;
            }
        } catch (Exception e) {
            System.err.println("OCR调用异常: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    // 解析 OpenAI 兼容模式响应
    private String tryParseOpenAICompat(String resp) {
        try {
            Type t = new TypeToken<Map<String, Object>>() {
            }.getType();
            Map<String, Object> map = gson.fromJson(resp, t);
            Object choicesObj = map.get("choices");
            if (choicesObj instanceof List<?> choices && !choices.isEmpty()) {
                Object first = choices.get(0);
                if (first instanceof Map<?, ?> choice) {
                    Object messageObj = choice.get("message");
                    if (messageObj instanceof Map<?, ?> message) {
                        Object content = message.get("content");
                        if (content instanceof String s) {
                            return s;
                        }
                        if (content instanceof List<?> items) {
                            // 有些兼容实现会返回列表，提取其中的文本项
                            StringBuilder sb = new StringBuilder();
                            for (Object item : items) {
                                if (item instanceof Map<?, ?> m) {
                                    Object type = m.get("type");
                                    Object text = m.get("text");
                                    if (Objects.equals(type, "text") && text instanceof String ts) {
                                        sb.append(ts).append("\n");
                                    }
                                }
                            }
                            String out = sb.toString().trim();
                            if (!out.isEmpty()) {
                                return out;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    // 解析原生多模态响应
    private String tryParseMultimodal(String resp) {
        try {
            Type t = new TypeToken<Map<String, Object>>() {
            }.getType();
            Map<String, Object> map = gson.fromJson(resp, t);
            Object outputObj = map.get("output");
            if (outputObj instanceof Map<?, ?> output) {
                Object choicesObj = output.get("choices");
                if (choicesObj instanceof List<?> choices && !choices.isEmpty()) {
                    Object first = choices.get(0);
                    if (first instanceof Map<?, ?> choice) {
                        Object messageObj = choice.get("message");
                        if (messageObj instanceof Map<?, ?> message) {
                            Object contentObj = message.get("content");
                            if (contentObj instanceof List<?> contentList) {
                                StringBuilder sb = new StringBuilder();
                                for (Object item : contentList) {
                                    if (item instanceof Map<?, ?> m) {
                                        Object type = m.get("type");
                                        Object text = m.get("text");
                                        if (Objects.equals(type, "text") && text instanceof String ts) {
                                            sb.append(ts).append("\n");
                                        }
                                    }
                                }
                                String out = sb.toString().trim();
                                if (!out.isEmpty()) {
                                    return out;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
