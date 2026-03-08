package com.example.mapper;

import com.example.entity.File;
import com.example.entity.FileQueryParam;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FileMapper {

    /**
     * 根据知识库ID获取文件列表
     */
    List<File> getFilesByKbId(@Param("kbId") String kbId, @Param("fileQueryParam") FileQueryParam fileQueryParam);

    /**
     * 根据ID获取文件详情
     */
    File getFileById(String id);

    /**
     * 创建文件记录
     */
    void createFile(File file);

    /**
     * 更新文件记录
     */
    void updateFile(File file);

    /**
     * 删除文件记录
     */
    void deleteFile(String id);
}
