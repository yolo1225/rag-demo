package com.example.service;

import com.example.entity.*;
import com.example.mapper.FileChunkMapper;
import com.example.mapper.FileMapper;
import com.example.mapper.VectorStoreMapper;
import com.example.processor.FileTypeProcessor;
import com.example.processor.MetadataExtractor;
import com.example.utils.AliyunOSSOperator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@Slf4j
public class FileProcessingService {

    @Autowired
    private WebSocketService webSocketService;

    @Autowired
    private FileTypeProcessor fileTypeProcessor;
    @Autowired
    private ChunkingStrategyService chunkingStrategyService;
    @Autowired
    private EmbeddingService embeddingService;
    @Autowired
    private FileChunkMapper fileChunkMapper;
    @Autowired
    private VectorStoreMapper vectorStoreMapper;
    @Autowired
    private AliyunOSSOperator aliyunOSSOperator;
    @Autowired
    private MetadataExtractor metadataExtractor;
    @Autowired
    private FileMapper fileMapper;

    // 存储文件处理进度
    private final Map<String, Integer> fileProgressMap = new ConcurrentHashMap<>();

    /**
     * 处理上传的文件
     */

    @Async
    public void processFile(MultipartFile file,File file1) {

        try {
            log.info("开始处理文件: {}, ID: {}", file1.getFileName(), file1.getId());
            String ossUrl = null;
            // 1. 文件上传到OSS
            if (!file.isEmpty()) {
                String originalFileName = file.getOriginalFilename();
                String extName = originalFileName.substring(originalFileName.lastIndexOf("."));
                String uniqueFileName = UUID.randomUUID().toString().replace("-", "") + extName;
                ossUrl = aliyunOSSOperator.upload(file.getBytes(), uniqueFileName);

                log.info("文件上传到OSS成功: {}", ossUrl);
            }

            // 更新进度并发送状态
            updateFileProgress(file1.getId(), 10, "文件上传完成，准备处理");
            webSocketService.sendFileStatusUpdate(file1.getKbId(), file1.getId(), "上传中", "文件上传完成，准备处理");

            // 2. 提取文本
            updateFileProgress(file1.getId(), 20, "正在分析文件内容");
            webSocketService.sendFileProcessingProgress(file1.getKbId(), file1.getId(), 20, "正在分析文件内容");
            FileContent fileContent = fileTypeProcessor.processFile(file);
            String textContent = fileContent.getTextContent();
            List<String> imageText = new ArrayList<>();
            // 处理图片
            if (fileContent.getImageContents() != null && !fileContent.getImageContents().isEmpty()) {
                updateFileProgress(file1.getId(), 25, "正在处理图片内容");
                webSocketService.sendFileProcessingProgress(file1.getKbId(), file1.getId(), 25, "正在处理图片内容");
                List<ImageContent> imageConTent = fileContent.getImageContents();
                imageText = processImages(imageConTent);
                // 将图片文本和语义信息合并到主文本中
                for (int i = 0; i < imageConTent.size(); i++) {
                    ImageContent imageContent = imageConTent.get(i);
                    if (imageContent.getOcrText() != null && !imageContent.getOcrText().isEmpty()) {
                        // 添加图片标记
                        textContent += "\n[图片 " + (i + 1) + "]\n";
                        // 添加OCR文本
                        textContent += imageContent.getOcrText() + "\n";
                        // 添加语义信息（如果有）
                        if (imageContent.getMetadata() != null) {
                            Map<String, Object> metadata = imageContent.getMetadata();
                            // 添加关键词
                            if (metadata.containsKey("keywords")) {
                                List<String> keywords = (List<String>) metadata.get("keywords");
                                if (!keywords.isEmpty()) {
                                    textContent += "关键词: " + String.join(", ", keywords) + "\n";
                                }
                            }
                            // 添加主题
                            if (metadata.containsKey("topic")) {
                                textContent += "主题: " + metadata.get("topic") + "\n";
                            }
                            // 添加可能的问题
                            if (metadata.containsKey("potential_questions")) {
                                List<String> questions = (List<String>) metadata.get("potential_questions");
                                if (!questions.isEmpty()) {
                                    textContent += "相关问题: " + String.join(" ", questions) + "\n";
                                }
                            }
                        }
                    }
                }
            }
            TimeUnit.SECONDS.sleep(2);

            // 3. 分块处理
            updateFileProgress(file1.getId(), 40, "正在进行分块处理");
            webSocketService.sendFileProcessingProgress(file1.getKbId(), file1.getId(), 40, "正在进行分块处理");
            List<TextChunk> textChunks = chunkingStrategyService.executeChunking(file1.getChunkingMethod(), textContent, 1024,0);
            // if(!imageText.isEmpty() && imageText != null){
            //     for(String image_text : imageText){
            //         List<TextChunk> imageChunks = chunkingStrategyService.executeChunking(chunkingMethod, image_text, 1024,0);
            //     }
            // }


            TimeUnit.SECONDS.sleep(3);

            // 4. 矢量化处理
            updateFileProgress(file1.getId(), 60, "正在进行矢量化处理");
            webSocketService.sendFileProcessingProgress(file1.getKbId(), file1.getId(), 60, "正在进行矢量化处理");
            List<String> chunkContents = textChunks.stream()
                    .map(TextChunk::getContent)
                    .collect(java.util.stream.Collectors.toList());
            List<List<Double>> embeddings = embeddingService.batchGenerateEmbeddings(chunkContents);
            if (embeddings == null || embeddings.isEmpty()) {
                throw new Exception("生成嵌入失败：返回结果为空");
            }
            // 检查每个嵌入向量
            for (int i = 0; i < embeddings.size(); i++) {
                List<Double> embedding = embeddings.get(i);
                if (embedding == null || embedding.isEmpty()) {
                    log.warn("第 {} 个分块生成嵌入失败", i);
                }
            }
            TimeUnit.SECONDS.sleep(5);

            // 5. 存储分块和向量
            updateFileProgress(file1.getId(), 80, "正在存储处理结果");
            webSocketService.sendFileProcessingProgress(file1.getKbId(), file1.getId(), 80, "正在存储处理结果");
            storeChunksAndVectors(file1.getId(), textChunks, embeddings, file1.getChunkingMethod());
            TimeUnit.SECONDS.sleep(2);

            // 6. 处理完成
            updateFileProgress(file1.getId(), 100, "文件处理完成");
            webSocketService.sendFileStatusUpdate(file1.getKbId(), file1.getId(), "处理成功", "文件处理完成");

            // 更新文件状态
            updateFileStatus(ossUrl, textChunks.size(),file1);
            log.info("文件处理完成: {}, ID: {}", file1.getFileName(), file1.getId());

        } catch (Exception e) {
            log.error("文件处理失败: {}", e.getMessage(), e);
            webSocketService.sendFileStatusUpdate(file1.getKbId(), file1.getId(), "处理失败", "文件处理失败: " + e.getMessage());

            // 更新文件状态
            if (file1 != null) {
                file1.setStatus("处理失败");
                file1.setUpdatedAt(LocalDateTime.now());
                log.info("文件状态已更新为: 处理失败");
            }
        }

    }

    private void storeChunksAndVectors(String fileId, List<TextChunk> textChunks,
                                       List<List<Double>> embeddings, String chunkingMethod) throws Exception {

        try {
            batchStoreChunksAndVectors(fileId, textChunks, embeddings, chunkingMethod);
        } catch (Exception e) {
            log.error("存储分块和向量时出错: {}", e.getMessage(), e);
            throw e; // 重新抛出异常，让调用方处理
        }
    }


    private List<String> processImages(List<ImageContent> imageContents) {
        List<String> imageText = new ArrayList<>();
        for (ImageContent imageContent : imageContents) {
            imageText.add(imageContent.getOcrText());
        }
        return imageText;
    }
    private void updateFileProgress(String fileId, int progress, String message) {
        fileProgressMap.put(fileId, progress);
    }

    public int getFileProgress(String fileId) {
        return fileProgressMap.getOrDefault(fileId, 0);
    }

    private void updateFileStatus(String ossUrl, int chunkCount,
                                  File fileEntity) {

        if (fileEntity != null) {
            fileEntity.setStatus("已上传");
            fileEntity.setChunkCount(chunkCount);
            fileEntity.setFilePath(ossUrl);
            fileEntity.setUpdatedAt(LocalDateTime.now());
            // 更新数据库中的文件状态
            fileMapper.updateFile(fileEntity);
            log.info("文件状态已更新为: 已上传");
        }
    }
    private void batchStoreChunksAndVectors(String fileId, List<TextChunk> textChunks,
                                            List<List<Double>> embeddings, String chunkingMethod) throws Exception {
        if (fileId == null || textChunks == null || embeddings == null) {
            log.warn("批量存储分块和向量时参数为空，跳过处理");
            return;
        }
        List<FileChunk> chunks = new ArrayList<>();
        List<VectorStore> vectors = new ArrayList<>();
        int startPos = 0;

        for (int i = 0; i < textChunks.size(); i++) {
            TextChunk textChunk = textChunks.get(i);
            List<Double> embedding = embeddings.get(i);
            int endPos = startPos + textChunk.getContent().length();

            // 创建分块对象
            try {

                FileChunk fileChunk = new FileChunk();
                Map<String, Object> chunkMetadata = metadataExtractor.extractChunkMetadata(
                        textChunk.getContent(), i, startPos, endPos,
                        chunkingMethod, textChunk.getParentId(), textChunk.getLevel());
                String chunkMetadataJson = metadataExtractor.serializeMetadata(chunkMetadata);
                fileChunk.setMetadata(chunkMetadataJson);
                // 使用TextChunk的ID作为FileChunk的ID，确保父子关系正确
                fileChunk.setId(textChunk.getId() != null ? textChunk.getId() : UUID.randomUUID().toString());
                fileChunk.setFileId(fileId);
                fileChunk.setChunkIndex(i);
                fileChunk.setContent(textChunk.getContent());
                fileChunk.setCreatedAt(LocalDateTime.now());
                fileChunk.setUpdatedAt(LocalDateTime.now());
                chunks.add(fileChunk);

                // 创建向量对象
                VectorStore vectorStore = new VectorStore();
                vectorStore.setId(UUID.randomUUID().toString());
                vectorStore.setChunkId(fileChunk.getId());
                String pgVector = "[" +
                        embedding.stream()
                                .map(v -> String.format("%.6f", v))
                                .collect(Collectors.joining(", ")) +
                        "]";
                vectorStore.setEmbedding(pgVector);
                vectorStore.setCreatedAt(LocalDateTime.now());
                vectorStore.setUpdatedAt(LocalDateTime.now());
                vectors.add(vectorStore);

                startPos = endPos;
            } catch (Exception e) {
                log.error("处理第 {} 个分块时出错: {}", i, e.getMessage(), e);
            }
        }


        // 批量插入
        if (!chunks.isEmpty()) {
            try {
                fileChunkMapper.batchInsertChunks(chunks);
            } catch (Exception e) {
                log.error("批量插入分块时出错: {}", e.getMessage(), e);
                throw e; // 重新抛出异常，让调用方处理
            }
        }
        if (!vectors.isEmpty()) {
            try {
                vectorStoreMapper.batchInsertVectors(vectors);
            } catch (Exception e) {
                log.error("批量插入向量时出错: {}", e.getMessage(), e);
                throw e; // 重新抛出异常，让调用方处理
            }
        }
    }
}