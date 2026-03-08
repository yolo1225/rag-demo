package com.example.service;

import com.example.entity.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;
import java.util.List;
import java.util.Map;

public interface FileService {
    /**
     * 获取知识库的文件列表
     */
    List<Map<String, Object>> getFilesByKbId(User user, String kbId, FileQueryParam fileQueryParam);
    /**
     * 获取单个文件详情
     */
    File getFileById(User user, String fileId);

    /**
     * 删除文件记录
     */
    void deleteFile(User user, String fileId);

    /**
     * 更新文件记录
     */
    void updateFile(User user, File file);

    /**
     * 重命名文件
     */
    void renameFile(User user, String fileId, String newFileName);

    File createFile(User user, MultipartFile file, String kbId, String chunkingMethod);

    /**
     * 获取文件文本内容
     */
    String getFileContent(User user, String fileId);

    /**
     * 获取文件字节内容
     */
    byte[] getFileBytes(User user, String fileId);

    /**
     * 获取文件分段列表
     */
    Map<String, Object> getFileSegments(User user,String fileId, int page, int size, String search, String chunkType);
    /**
     * 删除文件分段
     */
    void deleteFileSegment(User user, String segmentId);

    /**
     * 流式获取文件内容
     */
    void getFileStream(User user, String fileId, OutputStream outputStream);

    /**
     * 获取指定父块的子块列表
     */
    Map<String, Object> getParentChildren(User user, String fileId, String parentId, int page, int size);
    
    /**
     * 获取所有父块列表（包含子块数量统计）
     */
    Map<String, Object> getParentSegments(User user, String fileId, int page, int size);
}
