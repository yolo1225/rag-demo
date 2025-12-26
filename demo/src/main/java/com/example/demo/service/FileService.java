package com.example.demo.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.entity.ChunkingMethod;
import com.example.demo.entity.DocumentVector;
import com.example.demo.entity.File;
import com.example.demo.handler.SocketIOEventHandler;
import com.example.demo.repository.DocumentVectorRepository;
import com.example.demo.repository.FileRepository;
import com.example.demo.repository.KnowledgeBaseRepository;
import com.example.demo.service.chunking.ChunkingStrategy;
import com.example.demo.service.fileprocessor.ExcelProcessor;
import com.example.demo.util.ImageSizeUtil;
import com.example.demo.util.SplitterUtil;
import com.example.demo.util.VectorUtil;


@Service
public class FileService {

    @Autowired
    private FileRepository fileRepository;

    @Autowired
    private KnowledgeBaseRepository knowledgeBaseRepository;

    @Autowired
    private DocumentVectorRepository documentVectorRepository;

    @Autowired
    private EmbeddingService embeddingService;
    @Autowired
    private ExcelProcessor excelProcessor;

    @Autowired
    private ParentChildSearchService parentChildSearchService;
    @Autowired
    private ChunkingStrategyFactory chunkingStrategyFactory;

    /**
     * 获取EmbeddingService实例
     *
     * @return EmbeddingService实例
     */
    public EmbeddingService getEmbeddingService() {
        return embeddingService;
    }

    @Autowired
    private DeepSeekService deepSeekService;

    @Autowired
    private OcrService ocrService;

    @Autowired
    private SocketIOEventHandler socketIOEventHandler;


    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    @Transactional
    public Optional<File> uploadFile(Long knowledgeBaseId, MultipartFile multipartFile, String tempFileId, String chunkingMethod) throws IOException {
        return knowledgeBaseRepository.findById(knowledgeBaseId)
                .map(knowledgeBase -> {
                    File savedFile = null;
                    Path filePath = null;

                    try {
                        // 发送文件上传开始消息
                        if (tempFileId != null) {
                            socketIOEventHandler.sendFileStatusUpdate(
                                String.valueOf(knowledgeBaseId), 
                                tempFileId, 
                                "上传中", 
                                "开始上传文件..."
                            );
                        }

                        // 确保上传目录存在
                        Path uploadPath = Paths.get(uploadDir);
                        if (!Files.exists(uploadPath)) {
                            Files.createDirectories(uploadPath);
                        }

                        // 生成唯一文件名
                        String originalFilename = multipartFile.getOriginalFilename();
                        String fileExtension = "";
                        if (originalFilename != null && originalFilename.contains(".")) {
                            fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
                        }
                        String filename = UUID.randomUUID().toString() + fileExtension;

                        // 发送文件保存进度消息
                        if (tempFileId != null) {
                            socketIOEventHandler.sendFileProcessingProgress(
                                String.valueOf(knowledgeBaseId), 
                                tempFileId, 
                                20, 
                                "正在保存文件..."
                            );
                        }

                        // 保存文件
                        filePath = uploadPath.resolve(filename);
                        Files.copy(multipartFile.getInputStream(), filePath);

                        // 创建文件记录
                        File file = new File();
                        file.setFileName(originalFilename);
                        file.setFilePath(filePath.toString());
                        file.setCreatedAt(LocalDateTime.now());
                        file.setKnowledgeBase(knowledgeBase);
                        file.setChunkingMethod(chunkingMethod != null ? chunkingMethod : "RECURSIVE");
                        savedFile = fileRepository.save(file);

                        // 发送文件处理进度消息
                        if (tempFileId != null) {
                            socketIOEventHandler.sendFileProcessingProgress(
                                String.valueOf(knowledgeBaseId), 
                                tempFileId, 
                                40, 
                                "文件保存完成，开始处理..."
                            );
                        }

                        // 提取文本并生成向量 - 这是必须成功的步骤
                        vectorizeFileWithProgress(savedFile, multipartFile, tempFileId, String.valueOf(knowledgeBaseId));

                        // 发送处理完成消息
                        if (tempFileId != null) {
                            socketIOEventHandler.sendFileStatusUpdate(
                                String.valueOf(knowledgeBaseId), 
                                tempFileId, 
                                "处理成功", 
                                "文件处理完成"
                            );
                        }

                        return savedFile;
                    } catch (Exception e) {
                        // 发送处理失败消息
                        if (tempFileId != null) {
                            socketIOEventHandler.sendFileStatusUpdate(
                                String.valueOf(knowledgeBaseId), 
                                tempFileId, 
                                "处理失败", 
                                "文件处理失败: " + e.getMessage()
                            );
                        }

                        // 如果向量化失败，删除已保存的文件和记录
                        if (savedFile != null) {
                            try {
                                // 删除数据库记录
                                fileRepository.delete(savedFile);

                                // 删除实际文件
                                if (filePath != null) {
                                    Files.deleteIfExists(filePath);
                                }
                            } catch (Exception cleanupEx) {
                                System.err.println("清理失败的上传时出错: " + cleanupEx.getMessage());
                            }
                        }

                        // 抛出异常，表示上传失败
                        if (e instanceof IOException) {
                            throw new RuntimeException("无法保存文件", e);
                        } else if (e instanceof InterruptedException) {
                            throw new RuntimeException("向量化过程被中断", e);
                        } else {
                            throw new RuntimeException("文件向量化失败: " + e.getMessage(), e);
                        }
                    }
                });
    }
    private void vectorizeFileWithProgress(File savedFile, MultipartFile multipartFile, String tempFileId, String roomId) throws IOException, InterruptedException {
        // 发送文本提取进度消息
        if (tempFileId != null) {
            socketIOEventHandler.sendFileProcessingProgress(roomId, tempFileId, 60, "正在提取文本内容...");
        }

        vectorizeFile(savedFile, multipartFile);

        // 发送完成进度消息
        if (tempFileId != null) {
            socketIOEventHandler.sendFileProcessingProgress(roomId, tempFileId, 100, "向量生成完成");
        }
    }

    private void vectorizeFile(File file, MultipartFile multipartFile) throws IOException, InterruptedException {
        String fileName = file.getFileName().toLowerCase();
        boolean isPdf = fileName.endsWith(".pdf");
        boolean isDocx = fileName.endsWith(".docx");
        boolean isDoc = fileName.endsWith(".doc");
        boolean isImage = fileName.endsWith(".png") || fileName.endsWith(".jpg") || fileName.endsWith(".jpeg");
        boolean isExcel = fileName.endsWith(".xlsx") || fileName.endsWith("xls");
        int chunkSize = 512; // 每个块的最大字符数
        int overlap = 50;
        //处理图片
        if (isImage) {
            try {
                byte[] imageBytes = multipartFile.getBytes();
                imageBytes = ImageSizeUtil.resizeImage(imageBytes);
                String ocrText = ocrService.ocrImageToText(imageBytes);
                if (ocrText != null && !ocrText.isBlank()) {
                    List<String> chunks = SplitterUtil.split(ocrText);
                    for (int j = 0; j < chunks.size(); j++) {
                        saveVectorChunk(file, chunks.get(j), j, "Recursive");
                    }

                }
            } catch (IOException e) {
                System.err.println("为图片文件生成向量/OCR时出错: " + e.getMessage());
            } catch (Exception e) {
                System.err.println("为图片文件生成向量/OCR时错误: " + e.getMessage());
            }
            // 图片处理完成后直接返回，避免走文本提取
            return;
        } // 处理文档中的图像
        else if (isPdf || isDocx || isDoc) {
            try {
                List<byte[]> images = new ArrayList<>();

                // 从PDF提取图像
                if (isPdf) {
                    images = VectorUtil.extractImagesFromPdf(multipartFile.getBytes());
                } // 从DOCX提取图像
                else if (isDocx) {
                    images = VectorUtil.extractImagesFromDocx(multipartFile.getBytes());
                }
                // 从DOC提取图像 (暂不支持，可以扩展)
                else if (isDoc) {
                    System.err.println("警告：DOC 文件格式暂不支持图像提取");
                }

                // 处理提取的图像
                if (!images.isEmpty()) {
                    System.out.println("从文档中提取了 " + images.size() + " 张图像");

                    // 为每个图像生成向量
                    for (int i = 0; i < images.size(); i++) {
                        byte[] imageData = images.get(i);
                        imageData = ImageSizeUtil.resizeImage(imageData);
                        try {
                            // 对文档图像做 OCR + 文本向量
                            String ocrText = ocrService.ocrImageToText(imageData);

                            if (ocrText != null && !ocrText.isBlank()) {
                                List<String> chunks = SplitterUtil.split(ocrText);
                                for (int j = 0; j < chunks.size(); j++) {
                                    // 传递索引作为chunkIndex
                                    saveVectorChunk(file, chunks.get(j), i * 100 + j, "Recursive");
                                }

                            }
                            System.out.println("图片 " + i + " 向量生成完成");

                        } catch (Exception e) {
                            System.err.println("为文档中的图像生成向量/OCR时出错: " + e.getMessage());
                        }
                    }
                }

            } catch (Exception e) {
                System.err.println("为文档中的图像生成向量/OCR时出错: " + e.getMessage());
            }

        } else if (isExcel) {
            excelProcessor.processExcel(file, multipartFile, chunkSize, overlap);
            return;
        }
        // 提取文本内容
        String content = VectorUtil.extractText(multipartFile);
        if (content == null || content.trim().isEmpty()) {
            System.err.println("警告：无法从文件提取文本内容: " + file.getFileName());
            DocumentVector vector = new DocumentVector();
            vector.setContent("无法提取内容的文件: " + file.getFileName());
            vector.setFile(file);
            vector.setKnowledgeBase(file.getKnowledgeBase());
            float[] emptyEmbedding = embeddingService.generateEmbedding("EMPTY:" + file.getFileName());
            vector.setEmbedding(emptyEmbedding);
            vector.setCreatedAt(LocalDateTime.now());
            documentVectorRepository.save(vector);
            return;
        }

        // 使用策略模式进行分块
        try {
            ChunkingMethod method = ChunkingMethod.valueOf(file.getChunkingMethod());
            // 获取对应的分块策略
            ChunkingStrategy strategy = chunkingStrategyFactory.getStrategy(method);
            
            System.out.println("使用分块策略: " + strategy.getStrategyDescription());
            
            // 执行分块策略
            List<DocumentVector> chunks = strategy.chunk(file, content);
            
            // 保存所有分块到数据库
            for (DocumentVector chunk : chunks) {
                documentVectorRepository.save(chunk);
            }
            System.out.println("文件分块完成: " + file.getFileName() + ", 生成 " + chunks.size() + " 个向量块");
            
        } catch (Exception e) {
            System.err.println("分块策略执行失败: " + e.getMessage());
            // 异常情况，回退到默认的递归分块
            System.err.println("回退到默认递归分块策略...");
            try {
                ChunkingStrategy fallbackStrategy = chunkingStrategyFactory.getStrategy(ChunkingMethod.RECURSIVE);
                List<DocumentVector> fallbackChunks = fallbackStrategy.chunk(file, content);
                
                for (DocumentVector chunk : fallbackChunks) {
                    documentVectorRepository.save(chunk);
                }
                
                System.out.println("递归分块完成: " + file.getFileName() + ", 生成 " + fallbackChunks.size() + " 个向量块");
            } catch (Exception fallbackEx) {
                System.err.println("递归分块也失败: " + fallbackEx.getMessage());
                throw new RuntimeException("文件分块失败", e);
            }
        }
    }

    public List<File> getFilesByKnowledgeBaseId(Long knowledgeBaseId) {
        return fileRepository.findByKnowledgeBaseId(knowledgeBaseId);
    }

    public Optional<File> getFileByIdAndKnowledgeBaseId(Long id, Long knowledgeBaseId) {
        return fileRepository.findByIdAndKnowledgeBaseId(id, knowledgeBaseId);
    }

    @Transactional
    public boolean deleteFile(Long id) {
        return fileRepository.findById(id)
                .map(file -> {
                    try {
                        String pathStr = file.getFilePath();
                        if (pathStr != null && !pathStr.isBlank()) {
                            java.nio.file.Path path = java.nio.file.Paths.get(pathStr);
                            java.nio.file.Files.deleteIfExists(path);
                        }
                    } catch (Exception e) {
                        // 捕获所有异常，避免 500；保留删除数据库记录
                        e.printStackTrace();
                    }

                    // 直接按 fileId 批量删除向量，避免加载实体
                    documentVectorRepository.deleteByFileId(file.getId());

                    fileRepository.delete(file);
                    return true;
                })
                .orElse(false);
    }

    /**
     * 重命名文件
     *
     * @param id 文件ID
     * @param newName 新文件名
     * @return 更新后的文件对象
     */
    @Transactional
    public Optional<File> renameFile(Long id, String newName) {
        return fileRepository.findById(id)
                .map(file -> {
                    file.setFileName(newName);
                    return fileRepository.save(file);
                });
    }

    /**
     * 查询语义扩展 - 通过同义词和相关概念扩展查询
     *
     * @param query 原始查询
     * @return 扩展后的查询列表
     */
    public List<String> expandQuery(String query) {
        List<String> expandedQueries = new ArrayList<>();
        expandedQueries.add(query); // 保留原始查询

        try {
            //表格语义重写
            String tableRewritten = rewriteForTableSemantics(query);
            if (!tableRewritten.equals(query)) {
                expandedQueries.add(0, tableRewritten);
            }
            // 使用DeepSeek进行查询扩展
            String expandPrompt = String.format(
                    "你是一个智能查询转换助手。根据以下用户问题和你的判断，返回结果，"
                    + "你的返回结果必须是从下面三个选项选一个方案去生成结果，不要有其他内容："
                    + "1.你重写我的提问，给出新的提问句子，"
                    + "2.退回用户提问（只返回，请重新问），"
                    + "3.把我的问题分解成子问题，并给出所有子问题的提问句子。"
                    + "原始查询：%s", query);

            String expandedText = deepSeekService.generateText(expandPrompt);
            if (expandedText != null && !expandedText.trim().isEmpty()) {
                String[] lines = expandedText.split("\n");
                for (String line : lines) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.equals(query)) {
                        // 移除可能的编号前缀
                        trimmed = trimmed.replaceFirst("^\\d+[.、]\\s*", "");
                        if (!trimmed.isEmpty() && !expandedQueries.contains(trimmed)) {
                            expandedQueries.add(trimmed);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("查询扩展失败: " + e.getMessage());
        }

        return expandedQueries;
    }

    /**
     * 多查询融合检索
     *
     * @param knowledgeBaseId 知识库ID
     * @param queries 查询列表
     * @param limit 返回结果数量限制
     * @return 融合后的文档向量列表
     */
    public List<DocumentVector> searchWithMultipleQueries(Long knowledgeBaseId, List<String> queries, int limit) {
        Map<Long, DocumentVector> resultMap = new HashMap<>();
        Map<Long, Float> scoreMap = new HashMap<>();

        try {
            // 为每个查询生成嵌入并检索
            for (int i = 0; i < queries.size(); i++) {
                String query = queries.get(i);
                float[] queryembedding = embeddingService.generateEmbedding(query);
                // 转换为字符串
                String queryembeddingStr = VectorUtil.convertFloatArrayToString(queryembedding);
                // 根据问题向量检索
                List<DocumentVector> results = documentVectorRepository.findSimilarVectors(knowledgeBaseId, queryembeddingStr, limit * 2);
                // 判断是否为子块，如果为子块则去除并加入其对应的父块且保证不重复
                results = results.stream()
                        .filter(vector -> !vector.getChunkLevel().equals(1))
                        .map(vector -> {
                            if (vector.getParent() != null) {
                                return vector.getParent();
                            }
                            return vector;
                        })
                        .distinct()
                        .toList();

                // 计算权重（原始查询权重更高）
                float weight = (i == 0) ? 1.0f : 0.7f;

                // 融合结果
                for (DocumentVector doc : results) {
                    Long docId = doc.getId();
                    float[] docEmbedding = doc.getEmbedding();
                    float similarity = VectorUtil.calculateCosineSimilarity(embeddingService.generateEmbedding(query), docEmbedding);
                    float weightedScore = similarity * weight;

                    if (resultMap.containsKey(docId)) {
                        // 累加分数
                        scoreMap.put(docId, scoreMap.get(docId) + weightedScore);
                    } else {
                        resultMap.put(docId, doc);
                        scoreMap.put(docId, weightedScore);
                    }
                }
            }

            // 按融合分数排序并返回top-k结果
            return resultMap.values().stream()
                    .sorted((a, b) -> Float.compare(scoreMap.get(b.getId()), scoreMap.get(a.getId())))
                    .limit(limit)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            System.err.println("多查询检索失败: " + e.getMessage());
            // 降级到原始查询
            return searchSimilarDocuments(knowledgeBaseId, queries.get(0), limit);
        }
    }

    // 原始问题相似度检索
    public List<DocumentVector> searchSimilarDocuments(Long knowledgeBaseId, String query, int limit) {
        try {
            //生成查询嵌入
            float[] queryEmbedding = embeddingService.generateEmbedding(query);
            String str = VectorUtil.convertFloatArrayToString(queryEmbedding);
            //使用数据库原生向量查询
            return documentVectorRepository.findSimilarVectors(
                    knowledgeBaseId,
                    str,
                    Math.max(limit, 1)
            );
        } catch (Exception e) {
            System.err.println("原始相似度检索失败: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    //表格的查询重写
    public List<String> expandTableQuery(String query) {
        List<String> expanded = new ArrayList<>(expandQuery(query));

        // 添加表格语义扩展
        String tableEnhanced = rewriteForTableSemantics(query);
        if (!tableEnhanced.equals(query) && !expanded.contains(tableEnhanced)) {
            expanded.add(tableEnhanced);
        }

        return expanded;
    }

    private String rewriteForTableSemantics(String query) {
        // 检测表格相关关键词
        if (query.toLowerCase().contains("库存") || query.contains("stock")) {
            return query
                    .replaceAll("(?i)库存|stock", "Stock")
                    .replaceAll("小于|低于", "<")
                    .replaceAll("大于|高于", ">");
        }
        if (query.toLowerCase().contains("价格") || query.contains("price")) {
            return query
                    .replaceAll("(?i)价格|price", "Price")
                    .replaceAll("小于|低于", "<")
                    .replaceAll("大于|高于", ">");
        }
        return query;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveVectorChunk(File file, String chunk, int chunkIndex, String chunkType) {
        try {
            float[] embedding = embeddingService.generateEmbedding(chunk);
            DocumentVector vector = new DocumentVector();
            vector.setContent(chunk);
            vector.setFile(file);
            vector.setKnowledgeBase(file.getKnowledgeBase());
            vector.setCreatedAt(LocalDateTime.now());
            // 设置元数据
            Map<String, Object> metadataMap = VectorUtil.buildMetadata(file, chunk, chunkIndex, chunkType);
            vector.setMetadata(metadataMap);
            vector.setEmbedding(embedding);
            documentVectorRepository.save(vector);
        } catch (Exception e) {
            System.err.println("无法为文本块生成向量: " + e.getMessage());
        }
    }
    @Value("${rag.top-k:5}")
    private int ragTopK;

    public int getRagTopK() {
        return ragTopK;
    }
}
