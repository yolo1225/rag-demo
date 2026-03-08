package com.example.processor;

import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversation;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversationParam;
import com.alibaba.dashscope.aigc.multimodalconversation.MultiModalConversationResult;
import com.alibaba.dashscope.common.MultiModalMessage;
import com.alibaba.dashscope.common.Role;
import com.alibaba.dashscope.exception.ApiException;
import com.alibaba.dashscope.exception.NoApiKeyException;
import com.alibaba.dashscope.exception.UploadFileException;
import com.alibaba.dashscope.utils.Constants;
import com.example.entity.ImageContent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.List;
@Slf4j
@Component
public class ImageProcessor {
    static {
        Constants.baseHttpApiUrl = "https://dashscope.aliyuncs.com/api/v1";
    }

    public ImageContent process(byte[] imageData) throws NoApiKeyException, UploadFileException, IOException {
        ImageContent imageContent = new ImageContent();
        imageContent.setImageData(imageData);

        // 执行OCR（使用阿里云OCR）
        String ocrText = performOCRWithFallback(imageData); // 修改为带降级策略的方法
        imageContent.setOcrText(ocrText);

        // 提取并存储图片语义信息
        extractImageSemantics(imageContent);

        return imageContent;
    }

    /**
     * 提取图片语义信息并存储到metadata中
     */
    private void extractImageSemantics(ImageContent imageContent) {
        try {
            // 从OCR文本中提取语义信息
            Map<String, Object> metadata = new HashMap<>();

            // 提取关键词
            List<String> keywords = extractKeywords(imageContent.getOcrText());
            metadata.put("keywords", keywords);

            // 提取主题
            String topic = extractTopic(imageContent.getOcrText());
            metadata.put("topic", topic);

            // 提取结构信息
            Map<String, Object> structure = extractStructure(imageContent.getOcrText());
            metadata.put("structure", structure);

            // 提取可能的问题
            List<String> potentialQuestions = extractPotentialQuestions(imageContent.getOcrText());
            metadata.put("potential_questions", potentialQuestions);

            imageContent.setMetadata(metadata);
        } catch (Exception e) {
            log.warn("提取图片语义信息失败: {}", e.getMessage());
        }
    }

    /**
     * 从文本中提取关键词
     */
    private List<String> extractKeywords(String text) {
        List<String> keywords = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return keywords;
        }

        // 简单的关键词提取逻辑
        // 实际应用中可以使用更复杂的NLP库
        String[] words = text.split("\\s+|,");
        Map<String, Integer> wordCount = new HashMap<>();

        for (String word : words) {
            word = word.trim();
            if (word.length() > 1) { // 过滤太短的词
                wordCount.put(word, wordCount.getOrDefault(word, 0) + 1);
            }
        }

        // 按出现频率排序并取前10个
        wordCount.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(10)
                .forEach(entry -> keywords.add(entry.getKey()));

        return keywords;
    }

    /**
     * 从文本中提取主题
     */
    private String extractTopic(String text) {
        if (text == null || text.isEmpty()) {
            return "未知主题";
        }

        // 简单的主题提取逻辑
        // 实际应用中可以使用更复杂的NLP库
        String[] sentences = text.split("[。！？.!?]");
        if (sentences.length > 0) {
            return sentences[0].trim();
        }

        return "未知主题";
    }

    /**
     * 提取文本结构信息
     */
    private Map<String, Object> extractStructure(String text) {
        Map<String, Object> structure = new HashMap<>();
        if (text == null || text.isEmpty()) {
            return structure;
        }

        // 简单的结构提取逻辑
        String[] lines = text.split("\\n");
        List<String> headings = new ArrayList<>();
        List<String> paragraphs = new ArrayList<>();

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }

            // 简单判断标题（以数字、标点开头或全大写）
            if (line.matches("^[0-9]+[.、)]") || line.matches("^[A-Z]+$") || line.length() < 20) {
                headings.add(line);
            } else {
                paragraphs.add(line);
            }
        }

        structure.put("headings", headings);
        structure.put("paragraphs", paragraphs);
        structure.put("line_count", lines.length);

        return structure;
    }

    /**
     * 提取可能的问题
     */
    private List<String> extractPotentialQuestions(String text) {
        List<String> questions = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return questions;
        }

        // 简单的问题提取逻辑
        // 实际应用中可以使用更复杂的NLP库
        String[] sentences = text.split("[。！？.!?]");

        for (String sentence : sentences) {
            sentence = sentence.trim();
            if (sentence.isEmpty()) {
                continue;
            }

            // 基于关键词生成可能的问题
            if (sentence.contains("是") || sentence.contains("有") || sentence.contains("为") ||
                    sentence.contains("在") || sentence.contains("能")) {
                // 生成以疑问词开头的问题
                questions.add("什么是" + sentence + "？");
                questions.add(sentence + "是什么意思？");
                questions.add(sentence + "有什么作用？");
            }
        }

        // 去重并限制数量
        return questions.stream().distinct().limit(5).toList();
    }

    /**
     * 带自动降级策略的OCR：先尝试原图，失败后自动压缩重试
     */
    private String performOCRWithFallback(byte[] imageData) throws NoApiKeyException, UploadFileException, IOException {
        try {
            // 1. 尝试用高质量图片处理（150dpi等效）
            return performOCR(imageData, 1.0f);
        } catch (ApiException e) {
            if (e.getMessage().contains("TooLarge") || e.getMessage().contains("10485760")) {
                log.info("图片过大，尝试压缩后重试...");
                // 2. 降级策略：压缩到50%大小
                byte[] compressedData = compressImage(imageData, 0.5f);
                return performOCR(compressedData, 0.5f);
            }
            throw e;
        } catch (IOException e) {
            throw new UploadFileException("图片压缩失败: " + e.getMessage());
        }
    }

    /**
     * 执行OCR的核心方法，添加图片大小控制和字体处理优化
     */
    private String performOCR(byte[] imageData, float qualityFactor) throws NoApiKeyException, UploadFileException, IOException {
        // 检查图片大小（10MB API限制，留10%安全边际）
        if (imageData.length > 9 * 1024 * 1024) {
            log.warn("警告：图片大小超过安全阈值，强制压缩到50%%\n");
            imageData = compressImage(imageData, 0.5f);
        }

        String base64Image = Base64.getEncoder().encodeToString(imageData);
        MultiModalConversation conv = new MultiModalConversation();
        Map<String, Object> map = new HashMap<>();

        // 关键修复1：动态调整max_pixels基于图片大小
        int maxPixels = (int) (8388608 * qualityFactor); // 基础8M像素，按质量因子缩放

        map.put("image", "data:image/jpeg;base64," + base64Image);
        map.put("max_pixels", maxPixels); // 根据质量因子动态调整
        map.put("min_pixels", 3072);
        map.put("enable_rotate", true);

        // 关键修复2：优化OCR提示词，增强语义提取能力
        MultiModalMessage userMessage = MultiModalMessage.builder().role(Role.USER.getValue())
                .content(Arrays.asList(
                        map,
                        Collections.singletonMap("text", "请对图像进行全面分析并提取以下内容：\n1. 所有文字内容：包括不同字体、大小和颜色的文字，保持原始顺序和布局关系\n2. 图像语义描述：详细描述图像的主要内容、布局结构、关键元素及其关系\n3. 关键信息提取：识别并突出显示图像中的重要信息，如标题、重点、数据等\n4. 上下文理解：根据图像内容推断可能的主题、用途和背景信息\n\n要求：\n- 文字识别准确完整，模糊部分用?代替\n- 语义描述详细全面，涵盖视觉和逻辑信息\n- 保持信息的层次结构和关联性\n- 返回结构化的纯文本内容，便于后续检索和理解")
                )).build();

        MultiModalConversationParam param = MultiModalConversationParam.builder()
                .apiKey(System.getenv("DASHSCOPE_API_KEY"))
                .model("qwen-vl-ocr-latest")
                .message(userMessage)
                .build();

        // 添加超时处理逻辑，避免长时间无响应
        try {
            // 使用CompletableFuture实现超时控制
            String resultText = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try {
                    MultiModalConversationResult result = conv.call(param);
                    return result.getOutput().getChoices().get(0).getMessage().getContent().get(0).get("text").toString();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }).get(60, java.util.concurrent.TimeUnit.SECONDS); // 设置60秒超时
            return resultText;
        } catch (java.util.concurrent.TimeoutException e) {
            log.error("OCR处理超时：{}", e.getMessage());
            throw new IOException("图片处理超时，请稍后重试");
        } catch (Exception e) {
            if (e.getCause() instanceof NoApiKeyException) {
                throw (NoApiKeyException) e.getCause();
            } else if (e.getCause() instanceof UploadFileException) {
                throw (UploadFileException) e.getCause();
            } else if (e.getCause() instanceof IOException) {
                throw (IOException) e.getCause();
            } else {
                throw new IOException("图片处理失败：" + e.getMessage());
            }
        }
    }

    /**
     * 智能压缩图片：保持宽高比，降低分辨率
     */
    private byte[] compressImage(byte[] imageData, float scale) throws IOException {
        BufferedImage originalImage = ImageIO.read(new ByteArrayInputStream(imageData));

        // 计算新尺寸（保持宽高比）
        int newWidth = (int) (originalImage.getWidth() * scale);
        int newHeight = (int) (originalImage.getHeight() * scale);

        // 创建缩放后的图片
        BufferedImage scaledImage = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = scaledImage.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.drawImage(originalImage, 0, 0, newWidth, newHeight, null);
        g2d.dispose();

        // 转换为JPG并压缩质量
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(scaledImage, "jpg", baos);

        // 二次检查大小（极端情况进一步压缩）
        byte[] result = baos.toByteArray();
        if (result.length > 8 * 1024 * 1024 && scale > 0.3f) {
            return compressImage(imageData, scale * 0.8f); // 递归压缩
        }
        return result;
    }
}