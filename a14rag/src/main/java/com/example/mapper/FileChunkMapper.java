
package com.example.mapper;

import com.example.entity.FileChunk;
import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;
@Mapper
public interface FileChunkMapper {
    void insertChunk(FileChunk chunk);
    List<FileChunk> getChunksByFileId(String fileId);

    FileChunk getChunkById(String chunkId);
    void deleteChunksByFileId(String fileId);
    void deleteChunkById(String chunkId);
    void batchInsertChunks(List<FileChunk> chunks);
    List<FileChunk> getChunksByKbId(String kbId);

    // 新增方法：获取文件分段列表，支持搜索和分块类型过滤
    List<FileChunk> getFileChunks(@Param("fileId") String fileId, @Param("search") String search, @Param("chunkType") String chunkType);

    List<FileChunk> getChildChunks(@Param("fileId") String fileId, @Param("parentId") String parentId);

    // 新增方法：获取父块列表（仅包含父块）
    List<FileChunk> getParentChunks(String fileId);

    // 新增方法：批量获取多个父块的子块数量统计
    @MapKey("parentId")
    List<Map<String, Object>> getChildCountStats(String fileId, List<String> parentIds);
}