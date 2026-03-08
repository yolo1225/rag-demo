
package com.example.mapper;

import com.example.entity.VectorStore;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
@Mapper
public interface VectorStoreMapper {
    void insertVector(VectorStore vectorStore);
    List<VectorStore> getVectorsByChunkId(String chunkId);
    void deleteVectorsByChunkId(String chunkId);

    void batchInsertVectors(List<VectorStore> vectors);

    /**
     * 批量获取向量
     * @param chunkIds 分块ID列表
     * @return 向量列表
     */
    List<VectorStore> getVectorsByChunkIds(List<String> chunkIds);
}