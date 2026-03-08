package com.example.demo.service;

import java.io.InputStream;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.springframework.stereotype.Service;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

@Service
public class EmbeddingService {

    private static final String API_KEY;
    private static final String EMBEDDING_PROVIDER = "aliyun";

    // 阿里云多模态向量化API配置
    private static final String ALIYUN_API_KEY;
    private static final String ALIYUN_EMBEDDING_URL;
    private static final String ALIYUN_EMBEDDING_MODEL;
    private static final int VECTOR_DIM = 1152;

    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(30000))
            .build();
    private static final Gson gson = new Gson();

    static {
        Properties properties = new Properties();
        try {
            InputStream is = EmbeddingService.class.getResourceAsStream("/config.properties");
            if (is == null) {
                System.err.println("错误：无法找到config.properties文件");
                throw new RuntimeException("无法找到config.properties文件");
            }
            properties.load(is);

            // 加载API密钥
            API_KEY = properties.getProperty("key");
            if (API_KEY == null || API_KEY.trim().isEmpty()) {
                System.err.println("错误：API密钥为空");
                throw new RuntimeException("API密钥为空");
            }
            System.out.println("成功加载API密钥: " + API_KEY.substring(0, 5) + "...");

            // 加载阿里云多模态向量化API配置
            System.out.println("向量化提供商: " + EMBEDDING_PROVIDER);

            ALIYUN_API_KEY = properties.getProperty("aliyun_api_key");
            ALIYUN_EMBEDDING_URL = properties.getProperty("aliyun_embedding_url");
            ALIYUN_EMBEDDING_MODEL = properties.getProperty("aliyun_embedding_model", "tongyi-embedding-vision-plus");

            if (ALIYUN_API_KEY == null || ALIYUN_EMBEDDING_URL == null) {
                System.err.println("警告：阿里云多模态向量化API配置信息不完整");
            } else {
                System.out.println("成功加载阿里云多模态向量化API配置");
                System.out.println("阿里云模型: " + ALIYUN_EMBEDDING_MODEL);
            }
        } catch (Exception e) {
            System.err.println("加载配置时出错: " + e.getMessage());
            throw new RuntimeException("加载配置时出错", e);
        }
    }

    private static final java.util.Random random = new java.util.Random();

    /**
     * 生成图像的向量嵌入
     *
     * @param imageBytes 图像字节数组
     * @return 向量嵌入
     */
    public float[] generateImageEmbedding(byte[] imageBytes) {
        // 检查图像是否为空
        if (imageBytes == null || imageBytes.length == 0) {
            System.err.println("警告：图像内容为空，返回随机向量");
            return generateRandomEmbedding(1152);
        }

        // 检查阿里云API配置
        if (ALIYUN_API_KEY == null || ALIYUN_EMBEDDING_URL == null) {
            System.err.println("警告：阿里云API配置不完整，返回随机向量");
            return generateRandomEmbedding(1152);
        }

        // 最大重试次数和初始延迟
        int maxRetries = 3;
        int retryCount = 0;
        int retryDelayMs = 1000;

        System.out.println("开始生成图像的向量嵌入，图像大小: " + imageBytes.length + " 字节");

        while (retryCount < maxRetries) {
            try {
                // 将图像转换为Base64编码
                String base64Image = java.util.Base64.getEncoder().encodeToString(imageBytes);

                // 构建阿里云多模态向量化API请求体 - 使用与文本一致的API格式
                Map<String, Object> requestBody = new HashMap<>();
                Map<String, Object> input = new HashMap<>();
                List<Map<String, Object>> contents = new ArrayList<>();

                // 创建图像内容对象
                Map<String, Object> content = new HashMap<>();
                content.put("image", base64Image);
                contents.add(content);

                input.put("contents", contents);
                requestBody.put("model", ALIYUN_EMBEDDING_MODEL);
                requestBody.put("input", input);

                String requestJson = gson.toJson(requestBody);

                // 构建阿里云API请求
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(ALIYUN_EMBEDDING_URL))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + ALIYUN_API_KEY)
                        .timeout(java.time.Duration.ofSeconds(30000)) // 图像处理可能需要更长时间
                        .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                        .build();

                System.out.println("使用阿里云多模态向量化API处理图像: " + ALIYUN_EMBEDDING_MODEL);

                // 发送请求并处理响应
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int statusCode = response.statusCode();

                if (statusCode == 200) {

                    String responseBody = response.body();
                    Type mapType = new TypeToken<Map<String, Object>>() {
                    }.getType();
                    Map<String, Object> responseMap = gson.fromJson(responseBody, mapType);

                    // 处理阿里云多模态向量化API响应
                    if (responseMap.containsKey("output") && responseMap.get("output") instanceof Map) {
                        Map<?, ?> output = (Map<?, ?>) responseMap.get("output");
                        if (output.containsKey("embeddings") && output.get("embeddings") instanceof List) {
                            List<?> embeddings = (List<?>) output.get("embeddings");
                            if (!embeddings.isEmpty() && embeddings.get(0) instanceof Map) {
                                Map<?, ?> firstEmbedding = (Map<?, ?>) embeddings.get(0);
                                if (firstEmbedding.containsKey("embedding")) {
                                    Object embeddingObj = firstEmbedding.get("embedding");
                                    if (embeddingObj instanceof List) {
                                        List<?> embeddingList = (List<?>) embeddingObj;
                                        if (!embeddingList.isEmpty()) {
                                            float[] embedding = new float[embeddingList.size()];
                                            for (int i = 0; i < embeddingList.size(); i++) {
                                                if (embeddingList.get(i) instanceof Number) {
                                                    embedding[i] = ((Number) embeddingList.get(i)).floatValue();
                                                }
                                            }
                                            System.out.println("成功生成图像向量嵌入，维度: " + embedding.length);
                                            return ensureDimension(normalizeVector(embedding), VECTOR_DIM);
                                        }
                                    }
                                }
                            }
                        }
                    }

                    System.err.println("警告：无法从阿里云API响应中解析图像向量，返回随机向量");
                    return generateRandomEmbedding(1536);
                } else {
                    System.err.println("警告：阿里云API请求失败，状态码: " + statusCode);
                    System.err.println("响应内容: " + response.body());

                    // 增加重试次数和延迟
                    retryCount++;
                    if (retryCount < maxRetries) {
                        System.out.println("将在 " + retryDelayMs + "ms 后重试 (" + retryCount + "/" + maxRetries + ")");
                        Thread.sleep(retryDelayMs);
                        retryDelayMs *= 2;  // 指数退避
                    }
                }
            } catch (Exception e) {
                System.err.println("生成图像向量嵌入异常: " + e.getMessage());
                e.printStackTrace();

                // 增加重试次数和延迟
                retryCount++;
                if (retryCount < maxRetries) {
                    System.out.println("将在 " + retryDelayMs + "ms 后重试 (" + retryCount + "/" + maxRetries + ")");
                    try {
                        Thread.sleep(retryDelayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                    retryDelayMs *= 2;  // 指数退避
                }
            }
        }

        System.err.println("警告：多次尝试后仍无法生成图像向量嵌入，返回随机向量");
        return generateRandomEmbedding(1152);
    }

    /**
     * 生成随机向量，用于API调用失败时
     */
    private float[] generateRandomEmbedding(int size) {
        float[] embedding = new float[size];
        for (int i = 0; i < size; i++) {
            embedding[i] = (random.nextFloat() * 2 - 1) * 0.1f; // 生成-0.1到0.1之间的随机值
        }
        // 归一化向量
        float sum = 0;
        for (float v : embedding) {
            sum += v * v;
        }
        float norm = (float) Math.sqrt(sum);
        for (int i = 0; i < embedding.length; i++) {
            embedding[i] /= norm;
        }
        return embedding;
    }

    // 向量归一化：让不同模态在同一尺度上比较
    private float[] normalizeVector(float[] v) {
        if (v == null || v.length == 0) {
            return v;
        }
        double sum = 0.0;
        for (float x : v) {
            sum += x * x;
        }
        double norm = Math.sqrt(sum);
        if (norm == 0.0) {
            return v;
        }
        float[] out = new float[v.length];
        for (int i = 0; i < v.length; i++) {
            out[i] = (float) (v[i] / norm);
        }
        return out;
    }

    private float[] ensureDimension(float[] v, int targetDim) {
        if (v == null) {
            return null;
        }
        if (v.length == targetDim) {
            return v;
        }
        float[] out = new float[targetDim];
        System.arraycopy(v, 0, out, 0, Math.min(v.length, targetDim));
        return normalizeVector(out);
    }

    /**
     * 生成文本的向量嵌入
     *
     * @param text 输入文本
     * @return 向量嵌入
     */
    public float[] generateEmbedding(String text) {
        // 检查文本是否为空
        if (text == null || text.trim().isEmpty()) {
            System.err.println("警告：文本内容为空，返回随机向量");
            return generateRandomEmbedding(1152); // 返回默认维度的随机向量
        }

        // 限制文本长度，避免API请求过大
        String processedText = text;
        if (processedText.length() > 8000) {
            processedText = processedText.substring(0, 8000);
            System.out.println("文本已截断至8000字符");
        }

        // 最大重试次数和初始延迟
        int maxRetries = 3;
        int retryCount = 0;
        int retryDelayMs = 1000;

        System.out.println("开始生成文本的向量嵌入，文本长度: " + processedText.length() + " 字符");

        while (retryCount < maxRetries) {
            try {
                String requestJson;
                HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                        .timeout(java.time.Duration.ofSeconds(30000));  // 增加超时时间

                // 检查阿里云API配置
                if (ALIYUN_API_KEY == null || ALIYUN_EMBEDDING_URL == null) {
                    System.err.println("警告：阿里云API配置不完整，返回随机向量");
                    return generateRandomEmbedding(1152);
                }

                // 构建阿里云多模态向量化API请求体 - 使用最新的API格式
                Map<String, Object> requestBody = new HashMap<>();
                Map<String, Object> input = new HashMap<>();
                List<Map<String, Object>> contents = new ArrayList<>();

                // 创建文本内容对象
                Map<String, Object> textContent = new HashMap<>();
                textContent.put("text", processedText);
                contents.add(textContent);

                input.put("contents", contents);
                requestBody.put("model", ALIYUN_EMBEDDING_MODEL);
                requestBody.put("input", input);

                requestJson = gson.toJson(requestBody);

                // 构建阿里云API请求
                requestBuilder.uri(URI.create(ALIYUN_EMBEDDING_URL))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + ALIYUN_API_KEY)
                        .POST(HttpRequest.BodyPublishers.ofString(requestJson));

                System.out.println("使用阿里云多模态向量化API: " + ALIYUN_EMBEDDING_MODEL);

                // 完成请求构建
                HttpRequest request = requestBuilder.build();

                System.out.println("API请求体: " + requestJson.substring(0, Math.min(100, requestJson.length())) + "...");
                System.out.println("发送API请求到: " + request.uri());

                // 发送请求
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                int statusCode = response.statusCode();
                String responseBody = response.body();

                System.out.println("收到API响应，状态码: " + statusCode);

                // 处理成功响应
                if (statusCode == 200) {
                    Type mapType = new TypeToken<Map<String, Object>>() {
                    }.getType();
                    Map<String, Object> responseMap = gson.fromJson(responseBody, mapType);

                    // 处理阿里云多模态向量化API响应
                    if (responseMap.containsKey("output") && responseMap.get("output") instanceof Map) {
                        Map<?, ?> output = (Map<?, ?>) responseMap.get("output");
                        if (output.containsKey("embeddings") && output.get("embeddings") instanceof List) {
                            List<?> embeddings = (List<?>) output.get("embeddings");
                            if (!embeddings.isEmpty() && embeddings.get(0) instanceof Map) {
                                Map<?, ?> firstEmbedding = (Map<?, ?>) embeddings.get(0);
                                if (firstEmbedding.containsKey("embedding")) {
                                    Object embeddingObj = firstEmbedding.get("embedding");
                                    if (embeddingObj instanceof List) {
                                        List<?> embeddingList = (List<?>) embeddingObj;
                                        if (embeddingList != null && !embeddingList.isEmpty()) {
                                            // 转换嵌入向量
                                            float[] floatEmbedding = new float[embeddingList.size()];
                                            for (int i = 0; i < embeddingList.size(); i++) {
                                                if (embeddingList.get(i) instanceof Number) {
                                                    floatEmbedding[i] = ((Number) embeddingList.get(i)).floatValue();
                                                }
                                            }

                                            System.out.println("成功生成阿里云多模态向量嵌入，维度: " + floatEmbedding.length);
                                            return ensureDimension(normalizeVector(floatEmbedding), VECTOR_DIM);
                                        }
                                    }
                                }
                            }
                        }
                        System.err.println("警告：无法从阿里云API响应中解析向量: " + responseBody.substring(0, Math.min(200, responseBody.length())));
                    }
                }

            } catch (Exception e) {
                System.err.println("API调用异常: " + e.getClass().getName() + ": " + e.getMessage());
                e.printStackTrace();
            }

            // 重试
            retryCount++;
            if (retryCount < maxRetries) {
                System.out.println("第 " + retryCount + " 次重试...");
                try {
                    Thread.sleep(retryDelayMs);
                    retryDelayMs *= 2;  // 每次重试延迟时间翻倍
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    System.err.println("重试等待被中断");
                }
            }
        }

        // 所有重试都失败，返回随机向量
        System.err.println("警告：API调用失败，返回随机向量");
        return generateRandomEmbedding(1152); // 返回默认维度的随机向量
    }

}
