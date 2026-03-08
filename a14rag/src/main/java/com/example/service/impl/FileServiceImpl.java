package com.example.service.impl;

import com.example.entity.File;
import com.example.entity.FileChunk;
import com.example.entity.FileQueryParam;
import com.example.entity.KnowledgeBase;
import com.example.entity.User;
import com.example.mapper.FileChunkMapper;
import com.example.mapper.FileMapper;
import com.example.mapper.KnowledgeBaseMapper;
import com.example.mapper.VectorStoreMapper;
import com.example.service.FileProcessingService;
import com.example.service.FileService;
import com.example.utils.AliyunOSSOperator;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;

import lombok.extern.slf4j.Slf4j;

import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
@Slf4j
@Service
public class FileServiceImpl implements FileService {
    @Autowired
    private FileMapper fileMapper;
    @Autowired
    private FileProcessingService fileProcessingService;
    @Autowired
    private VectorStoreMapper vectorStoreMapper;
    @Autowired
    private FileChunkMapper fileChunkMapper;
    @Autowired
    private AliyunOSSOperator aliyunOSSOperator;
    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;
    @Override
    public List<Map<String, Object>> getFilesByKbId(User user, String kbId, FileQueryParam fileQueryParam) {
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(kbId);
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限访问该知识库的文件");
        }

        List<File> files = fileMapper.getFilesByKbId(kbId,fileQueryParam);

        // 转换为前端需要的格式
        List<Map<String, Object>> result = new ArrayList<>();
        for (File file : files) {
            Map<String, Object> fileMap = new HashMap<>();
            fileMap.put("id", file.getId());
            fileMap.put("name", file.getFileName());
            fileMap.put("chunkingMethod", file.getChunkingMethod());
            fileMap.put("status", file.getStatus());
            fileMap.put("time", file.getCreatedAt());
            fileMap.put("fileSize", file.getSize());
            fileMap.put("fileType", file.getType());
            fileMap.put("filePath",file.getFilePath());
            fileMap.put("segmentCount", file.getChunkCount());
            result.add(fileMap);
        }
        return result;
    }
    @Override
    public File getFileById(User user, String fileId) {
        File file = fileMapper.getFileById(fileId);
        if (file == null) {
            throw new RuntimeException("文件不存在");
        }
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(file.getKbId());
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限访问该文件");
        }
        return file;
    }

    @Override
    public void updateFile(User user, File file) {
        // 检查权限
        File existingFile = fileMapper.getFileById(file.getId());
        if (existingFile == null) {
            throw new RuntimeException("文件不存在");
        }
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(existingFile.getKbId());
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限更新该文件");
        }
        file.setUpdatedAt(LocalDateTime.now());
        fileMapper.updateFile(file);
    }
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteFile(User user, String fileId) {
        try {
            // 检查权限
            File file = fileMapper.getFileById(fileId);
            if (file == null) {
                throw new RuntimeException("文件不存在");
            }
            KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(file.getKbId());
            if (kb == null) {
                throw new RuntimeException("知识库不存在");
            }
            if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
                throw new RuntimeException("无权限删除该文件");
            }

            // 1. 获取文件的所有分块
            List<FileChunk> chunks = fileChunkMapper.getChunksByFileId(fileId);

            // 2. 对于每个分块，删除与之关联的向量
            for (FileChunk chunk : chunks) {
                vectorStoreMapper.deleteVectorsByChunkId(chunk.getId());
            }

            // 3. 删除文件的所有分块
            fileChunkMapper.deleteChunksByFileId(fileId);

            // 4. 删除文件本身
            fileMapper.deleteFile(fileId);
        } catch (Exception e) {
            // 记录错误日志
            throw new RuntimeException("删除文件失败: " + e.getMessage(), e);
        }
    }
    @Override
    public void renameFile(User user, String fileId, String newFileName) {
        File file = fileMapper.getFileById(fileId);
        if (file == null) {
            throw new RuntimeException("文件不存在");
        }
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(file.getKbId());
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限重命名该文件");
        }
        file.setFileName(newFileName);
        file.setUpdatedAt(LocalDateTime.now());
        fileMapper.updateFile(file);
    }
    @Transactional(rollbackFor = Exception.class)
    @Override
    public File createFile(User user, MultipartFile file, String kbId, String chunkingMethod) {
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(kbId);
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限在该知识库中创建文件");
        }

        File file1 = new File();
        file1.setId(java.util.UUID.randomUUID().toString());
        file1.setFileName(file.getOriginalFilename());
        file1.setKbId(kbId);
        file1.setChunkingMethod(chunkingMethod);
        file1.setStatus("处理中");
        file1.setCreatedAt(LocalDateTime.now());
        file1.setUpdatedAt(LocalDateTime.now());
        file1.setSize(file.getSize());
        file1.setType(file.getContentType());
        fileMapper.createFile(file1);
        // 启动异步文件处理
        fileProcessingService.processFile(file,file1);
        updateFile(user,file1);
        return file1;
    }

    @Override
    public String getFileContent(User user, String fileId) {
        File file = fileMapper.getFileById(fileId);
        if (file == null) {
            throw new RuntimeException("文件不存在");
        }
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(file.getKbId());
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限访问该文件内容");
        }

        try {
            // 从阿里云OSS获取文件内容
            byte[] fileBytes = aliyunOSSOperator.download(file.getFilePath());
            if (fileBytes == null) {
                throw new RuntimeException("文件内容为空");
            }

            // 根据文件扩展名判断是否为Word文档
            String fileName = file.getFileName().toLowerCase();
            if (fileName.endsWith(".docx") || fileName.endsWith(".doc")) {
                // 使用Apache POI提取Word文档内容，避免中文乱码
                return extractWordContent(fileBytes);
            } else {
                // 尝试以UTF-8编码读取文本
                try {
                    return new String(fileBytes, "UTF-8");
                } catch (Exception e) {
                    // 如果UTF-8失败，尝试其他编码
                    try {
                        return new String(fileBytes, "GBK");
                    } catch (Exception ex) {
                        // 最后尝试默认编码
                        return new String(fileBytes);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("获取文件内容失败: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] getFileBytes(User user, String fileId) {
        File file = fileMapper.getFileById(fileId);
        if (file == null) {
            throw new RuntimeException("文件不存在");
        }
        // 检查权限
        KnowledgeBase kb = knowledgeBaseMapper.getKnowledgeBaseById(file.getKbId());
        if (kb == null) {
            throw new RuntimeException("知识库不存在");
        }
        if (!"SUPER".equals(user.getRole()) && !user.getId().equals(kb.getCreatedBy())) {
            throw new RuntimeException("无权限访问该文件内容");
        }

        try {
            // 从阿里云OSS获取文件字节内容
            byte[] fileBytes = aliyunOSSOperator.download(file.getFilePath());
            if (fileBytes == null) {
                throw new RuntimeException("文件内容为空");
            }

            return fileBytes;
        } catch (Exception e) {
            throw new RuntimeException("获取文件字节内容失败: " + e.getMessage(), e);
        }
    }

    /**
     * 使用Apache POI提取Word文档内容
     */
    private String extractWordContent(byte[] fileBytes) throws Exception {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(fileBytes)) {
            if (fileBytes.length < 4) {
                return "";
            }

            // 检查文件头，判断是.doc还是.docx
            byte[] header = new byte[4];
            System.arraycopy(fileBytes, 0, header, 0, 4);
            String headerHex = bytesToHex(header);

            if (headerHex.equals("504b0304")) { // .docx (ZIP格式)
                XWPFDocument document = new XWPFDocument(bis);
                XWPFWordExtractor extractor = new XWPFWordExtractor(document);
                return extractor.getText();
            } else { // .doc
                HWPFDocument document = new HWPFDocument(bis);
                WordExtractor extractor = new WordExtractor(document);
                return extractor.getText();
            }
        }
    }

    /**
     * 将字节数组转换为十六进制字符串
     */
    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    @Override
    public Map<String, Object> getFileSegments(User user, String fileId, int page, int size, String search, String chunkType) {
        try {
            // 验证文件存在
            File file = fileMapper.getFileById(fileId);
            if (file == null) {
                throw new RuntimeException("文件不存在");
            }

            // 计算实际页码（前端从0开始，PageHelper从1开始）
            int actualPage = page + 1;

            // 使用PageHelper进行分页
            PageHelper.startPage(actualPage, size);

            // 获取分段列表
            List<FileChunk> chunks = fileChunkMapper.getFileChunks(fileId, search, chunkType);

            // 转换为Page对象以获取分页信息
            Page<FileChunk> pageInfo = (Page<FileChunk>) chunks;

            // 处理当前页的分段数据
            List<Map<String, Object>> processedChunks = processChunks(chunks);

//            // 调试日志
//            log.info("获取文件分段: fileId={}, chunkType={}, page={}, size={}, total={}, currentPageChunks={}",
//                    fileId, chunkType, page, size, pageInfo.getTotal(), processedChunks.size());

            // 统计各种类型的分块数量
            Map<String, Long> chunkTypeCounts = processedChunks.stream()
                    .collect(Collectors.groupingBy(chunk -> (String) chunk.get("chunkType"), Collectors.counting()));
//            log.info("当前页分块类型统计: {}", chunkTypeCounts);

            // 获取当前页的父块ID列表，为需要完整子块数量的父块进行统计
            List<String> parentIdsNeedFullCount = processedChunks.stream()
                    .filter(chunk -> "parent".equals(chunk.get("chunkType")) &&
                            Boolean.TRUE.equals(chunk.get("needFullChildCount")))
                    .map(chunk -> (String) chunk.get("id"))
                    .collect(Collectors.toList());

            if (!parentIdsNeedFullCount.isEmpty()) {
                // 批量获取子块数量统计
                List<Map<String, Object>> childCountStats = fileChunkMapper.getChildCountStats(fileId, parentIdsNeedFullCount);
                Map<String, Integer> childCountMap = childCountStats.stream()
                        .collect(Collectors.toMap(
                                stat -> (String) stat.get("parent_id"),
                                stat -> ((Number) stat.get("child_count")).intValue()
                        ));

                // 更新父块的子块数量
                for (Map<String, Object> chunk : processedChunks) {
                    if ("parent".equals(chunk.get("chunkType")) &&
                            Boolean.TRUE.equals(chunk.get("needFullChildCount"))) {
                        String chunkId = (String) chunk.get("id");
                        chunk.put("childCount", childCountMap.getOrDefault(chunkId, 0));
                        chunk.remove("needFullChildCount"); // 移除临时标记
                    }
                }
            }

            // 构建响应数据
            Map<String, Object> result = new HashMap<>();
            result.put("data", processedChunks);
            result.put("total", pageInfo.getTotal());
            result.put("page", page);
            result.put("size", size);
            result.put("totalPages", pageInfo.getPages());

            return result;
        } catch (Exception e) {
            throw new RuntimeException("获取文件分段列表失败: " + e.getMessage(), e);
        } finally {
            // 清除PageHelper的分页参数
            com.github.pagehelper.PageHelper.clearPage();
        }
    }
    @Override
    public void deleteFileSegment(User user, String segmentId) {
        try {
            // 删除分段对应的向量
            vectorStoreMapper.deleteVectorsByChunkId(segmentId);
            // 删除分段
            fileChunkMapper.deleteChunkById(segmentId);
        } catch (Exception e) {
            throw new RuntimeException("删除文件分段失败: " + e.getMessage(), e);
        }
    }

    /**
     * 处理分段数据，提取元数据中的信息
     */
    private List<Map<String, Object>> processChunks(List<FileChunk> chunks) {
        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Map<String, Object>> chunkMap = new HashMap<>();

        // 第一遍遍历：构建所有分段的基本信息
        for (FileChunk chunk : chunks) {
            Map<String, Object> chunkInfo = new HashMap<>();
            chunkInfo.put("id", chunk.getId());
            chunkInfo.put("content", chunk.getContent());
            chunkInfo.put("contentLength", chunk.getContent().length());
            chunkInfo.put("wordCount", countWords(chunk.getContent()));
            chunkInfo.put("createdAt", chunk.getCreatedAt());
            chunkInfo.put("updatedAt", chunk.getUpdatedAt());
            chunkInfo.put("chunkIndex", chunk.getChunkIndex());

            // 提取元数据中的信息
            Map<String, Object> metadata = chunk.getMetadataMap();
            if (metadata != null) {
                // 提取分块类型
                String chunkType = (String) metadata.get("chunk_type");

                // 如果没有chunk_type字段，根据level字段判断
                if (chunkType == null) {
                    Integer level = (Integer) metadata.get("level");
                    if (level != null) {
                        if (level == 0) {
                            chunkType = "parent";
                        } else {
                            chunkType = "child";
                        }
                    } else {
                        chunkType = "normal";
                    }
                }

                // 提取父块ID
                String parentId = (String) metadata.get("parentId");

                // 提取其他元数据信息
                chunkInfo.putAll(metadata);

                // 确保chunkType和parentId不被覆盖
                chunkInfo.put("chunkType", chunkType);
                if (parentId != null) {
                    chunkInfo.put("parentId", parentId);
                }
            } else {
                chunkInfo.put("chunkType", "normal");
            }

            chunkMap.put(chunk.getId(), chunkInfo);
            result.add(chunkInfo);
        }

        // 统计当前页中的子块，按父块ID分组
        Map<String, Integer> currentPageChildCountMap = new HashMap<>();
        for (Map<String, Object> chunkInfo : result) {
            String parentId = (String) chunkInfo.get("parentId");
            if (parentId != null) {
                currentPageChildCountMap.put(parentId, currentPageChildCountMap.getOrDefault(parentId, 0) + 1);
            }
        }

        // 为当前页的父块设置子块数量（仅基于当前页数据）
        for (Map<String, Object> chunkInfo : result) {
            String chunkId = (String) chunkInfo.get("id");
            if ("parent".equals(chunkInfo.get("chunkType"))) {
                // 设置当前页能看到的子块数量
                int currentPageChildCount = currentPageChildCountMap.getOrDefault(chunkId, 0);
                chunkInfo.put("childCount", currentPageChildCount);
                chunkInfo.put("currentPageChildCount", currentPageChildCount);

                // 初始化children列表，用于存储子块引用
                chunkInfo.put("children", new ArrayList<>());
            }
        }

        // 第二遍遍历：构建当前页的父子关系
        for (Map<String, Object> chunkInfo : result) {
            String parentId = (String) chunkInfo.get("parentId");
            if (parentId != null && chunkMap.containsKey(parentId)) {
                // 为父块添加子块引用
                Map<String, Object> parentInfo = chunkMap.get(parentId);
                List<Map<String, Object>> children = (List<Map<String, Object>>) parentInfo.get("children");
                if (children != null) {
                    // 创建子块的浅拷贝，避免循环引用
                    Map<String, Object> childCopy = new HashMap<>(chunkInfo);
                    // 移除可能的父引用，防止循环
                    childCopy.remove("parent");
                    children.add(childCopy);
                }

                // 只添加父块的基本信息，不添加完整的父块引用（避免循环）
                Map<String, Object> parentBasicInfo = new HashMap<>();
                parentBasicInfo.put("id", chunkMap.get(parentId).get("id"));
                parentBasicInfo.put("chunkType", "parent");
                chunkInfo.put("parent", parentBasicInfo);
            }
        }

        return result;
    }

    /**
     * 计算文本中的词数
     */
    private int countWords(String content) {
        if (content == null || content.isEmpty()) {
            return 0;
        }
        // 简单的词数统计，实际应用中可以使用更复杂的算法
        return content.split("\\s+").length;
    }

    @Override
    public void getFileStream(User user, String fileId, OutputStream outputStream) {
        File file = fileMapper.getFileById(fileId);
        if (file == null) {
            throw new RuntimeException("文件不存在");
        }

        try {
            // 使用流式下载
            aliyunOSSOperator.downloadToStream(file.getFilePath(), outputStream);
        } catch (Exception e) {
            throw new RuntimeException("获取文件流失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getParentSegments(User user, String fileId, int page, int size) {
        try {
            // 验证文件存在
            File file = fileMapper.getFileById(fileId);
            if (file == null) {
                throw new RuntimeException("文件不存在");
            }

            // 计算实际页码（前端从0开始，PageHelper从1开始）
            int actualPage = page + 1;

            // 使用PageHelper进行分页
            PageHelper.startPage(actualPage, size);

            // 获取父块列表
            List<FileChunk> parentChunks = fileChunkMapper.getParentChunks(fileId);

            // 转换为Page对象以获取分页信息
            Page<FileChunk> pageInfo = (Page<FileChunk>) parentChunks;

            // 处理父块数据
            List<Map<String, Object>> processedParents = new ArrayList<>();

            // 手动处理父块数据，确保正确设置chunkType和基本属性
            for (FileChunk chunk : parentChunks) {
                Map<String, Object> chunkInfo = new HashMap<>();
                chunkInfo.put("id", chunk.getId());
                chunkInfo.put("content", chunk.getContent());
                chunkInfo.put("contentLength", chunk.getContent().length());
                chunkInfo.put("wordCount", countWords(chunk.getContent()));
                chunkInfo.put("createdAt", chunk.getCreatedAt());
                chunkInfo.put("updatedAt", chunk.getUpdatedAt());
                chunkInfo.put("chunkIndex", chunk.getChunkIndex());

                // 确保设置为父块类型
                chunkInfo.put("chunkType", "parent");

                // 提取元数据中的其他信息
                Map<String, Object> metadata = chunk.getMetadataMap();
                if (metadata != null) {
                    chunkInfo.putAll(metadata);
                }

                // 初始化子块数量和children列表
                chunkInfo.put("childCount", 0);
                chunkInfo.put("children", new ArrayList<>());

                processedParents.add(chunkInfo);
            }

            // 获取所有父块的子块数量统计
            List<String> parentIds = processedParents.stream()
                    .map(parent -> (String) parent.get("id"))
                    .collect(Collectors.toList());

            if (!parentIds.isEmpty()) {
                List<Map<String, Object>> childCountStats = fileChunkMapper.getChildCountStats(fileId, parentIds);
                Map<String, Integer> childCountMap = childCountStats.stream()
                        .collect(Collectors.toMap(
                                stat -> (String) stat.get("parent_id"),
                                stat -> ((Number) stat.get("child_count")).intValue()
                        ));

                // 更新父块的子块数量
                for (Map<String, Object> parent : processedParents) {
                    String parentId = (String) parent.get("id");
                    parent.put("childCount", childCountMap.getOrDefault(parentId, 0));
                }
            }

            // 构建响应数据
            Map<String, Object> result = new HashMap<>();
            result.put("data", processedParents);
            result.put("total", pageInfo.getTotal());
            result.put("page", page);
            result.put("size", size);
            result.put("totalPages", pageInfo.getPages());

            return result;
        } catch (Exception e) {
            throw new RuntimeException("获取父块列表失败: " + e.getMessage(), e);
        } finally {
            // 清除PageHelper的分页参数
            com.github.pagehelper.PageHelper.clearPage();
        }
    }

    @Override
    public Map<String, Object> getParentChildren(User user, String fileId, String parentId, int page, int size) {
        try {
            // 验证文件存在
            File file = fileMapper.getFileById(fileId);
            if (file == null) {
                throw new RuntimeException("文件不存在");
            }

            // 验证父块存在
            FileChunk parentChunk = fileChunkMapper.getChunkById(parentId);
            if (parentChunk == null) {
                throw new RuntimeException("父块不存在");
            }

            // 计算实际页码（前端从0开始，PageHelper从1开始）
            int actualPage = page + 1;

            // 使用PageHelper进行分页
            PageHelper.startPage(actualPage, size);

            // 获取子块列表
            List<FileChunk> childChunks = fileChunkMapper.getChildChunks(fileId, parentId);

            // 转换为Page对象以获取分页信息
            Page<FileChunk> pageInfo = (Page<FileChunk>) childChunks;

            log.info("获取父块 {} 的子块，找到 {} 个子块", parentId, childChunks.size());

            // 处理子块数据
            List<Map<String, Object>> processedChildren = new ArrayList<>();
            Map<String, Object> parentInfo = null;

            // 先处理父块信息
            Map<String, Object> parentMetadata = parentChunk.getMetadataMap();
            parentInfo = new HashMap<>();
            parentInfo.put("id", parentChunk.getId());
            parentInfo.put("content", parentChunk.getContent());
            parentInfo.put("contentLength", parentChunk.getContent().length());
            parentInfo.put("wordCount", countWords(parentChunk.getContent()));
            parentInfo.put("createdAt", parentChunk.getCreatedAt());
            parentInfo.put("updatedAt", parentChunk.getUpdatedAt());
            parentInfo.put("chunkType", "parent");
            if (parentMetadata != null) {
                parentInfo.putAll(parentMetadata);
            }

            // 处理子块数据
            for (FileChunk childChunk : childChunks) {
                Map<String, Object> childInfo = new HashMap<>();
                childInfo.put("id", childChunk.getId());
                childInfo.put("content", childChunk.getContent());
                childInfo.put("contentLength", childChunk.getContent().length());
                childInfo.put("wordCount", countWords(childChunk.getContent()));
                childInfo.put("createdAt", childChunk.getCreatedAt());
                childInfo.put("updatedAt", childChunk.getUpdatedAt());
                childInfo.put("chunkType", "child");
                childInfo.put("parentId", parentId);
                childInfo.put("parent", parentInfo); // 添加父块引用
                childInfo.put("chunkIndex", childChunk.getChunkIndex());

                // 提取子块的元数据
                Map<String, Object> childMetadata = childChunk.getMetadataMap();
                if (childMetadata != null) {
                    childInfo.putAll(childMetadata);
                }

                processedChildren.add(childInfo);
            }

            // 构建响应数据
            Map<String, Object> result = new HashMap<>();
            result.put("data", processedChildren);
            result.put("total", pageInfo.getTotal());
            result.put("page", page);
            result.put("size", size);
            result.put("totalPages", pageInfo.getPages());
            result.put("parent", parentInfo); // 包含父块信息

            return result;
        } catch (Exception e) {
            throw new RuntimeException("获取父块的子块列表失败: " + e.getMessage(), e);
        } finally {
            // 清除PageHelper的分页参数
            com.github.pagehelper.PageHelper.clearPage();
        }
    }
}
