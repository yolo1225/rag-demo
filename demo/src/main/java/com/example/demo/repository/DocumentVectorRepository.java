package com.example.demo.repository;

import com.example.demo.entity.DocumentVector;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DocumentVectorRepository extends JpaRepository<DocumentVector, Long> {

    @Query(value = "SELECT * FROM document_vectors WHERE knowledge_base_id = :knowledgeBaseId",
            nativeQuery = true)
    List<DocumentVector> findAllByKnowledgeBaseId(@Param("knowledgeBaseId") Long knowledgeBaseId);

    @Query(value = "SELECT * FROM document_vectors WHERE knowledge_base_id = :knowledgeBaseId LIMIT :limit",
            nativeQuery = true)
    List<DocumentVector> findByKnowledgeBaseId(
            @Param("knowledgeBaseId") Long knowledgeBaseId,
            @Param("limit") int limit);

    @Query(value = "SELECT * FROM document_vectors "
            + "WHERE knowledge_base_id = :kbId "
            + "ORDER BY embedding <-> CAST(:embedding AS vector(1152)) "
            + "LIMIT :limit",
            nativeQuery = true)
    List<DocumentVector> findSimilarVectors(
            @Param("kbId") Long kbId,
            @Param("embedding") String embedding,
            @Param("limit") int limit);

    // 文件关联查询
    List<DocumentVector> findByFileId(Long fileId);

    // 按Excel工作表名查询
    @Query(value = "SELECT * FROM document_vectors "
            + "WHERE knowledge_base_id = :kbId "
            + "AND metadata->>'sheet_name' = :sheetName "
            + "ORDER BY embedding <-> CAST(:embedding AS vector(1152)) "
            + "LIMIT :limit",
            nativeQuery = true)
    List<DocumentVector> findBySheetName(
            @Param("kbId") Long kbId,
            @Param("sheetName") String sheetName,
            @Param("embedding") String embedding,
            @Param("limit") int limit);

    // 按表格类型查询
    @Query(value = "SELECT * FROM document_vectors "
            + "WHERE knowledge_base_id = :kbId "
            + "AND metadata->>'table_type' = :tableType "
            + "ORDER BY embedding <-> CAST(:embedding AS vector(1152)) "
            + "LIMIT :limit",
            nativeQuery = true)
    List<DocumentVector> findByTableType(
            @Param("kbId") Long kbId,
            @Param("tableType") String tableType,
            @Param("embedding") String embedding,
            @Param("limit") int limit);

    @Query(value = "SELECT * FROM document_vectors "
            + "WHERE knowledge_base_id = :kbId "
            + "AND metadata->>:key = :value "
            + "ORDER BY embedding <-> CAST(:embedding AS vector(1152)) "
            + "LIMIT :limit",
            nativeQuery = true)
    List<DocumentVector> findByMetadata(
            @Param("kbId") Long kbId,
            @Param("key") String key,
            @Param("value") String value,
            @Param("embedding") String embedding,
            @Param("limit") int limit);
    //按ChunkType查询
    @Query(value = "SELECT * FROM document_vectors "
            + "WHERE knowledge_base_id = :kbId "
            + "AND chunk_type = :chunkType "
            + "ORDER BY embedding <-> CAST(:embedding AS vector(1152)) "
            + "LIMIT :limit",
            nativeQuery = true)
    List<DocumentVector> findByChunkType(
            @Param("kbId") Long kbId,
            @Param("chunkType") String chunkType,
            @Param("embedding") String embedding,
            @Param("limit") int limit);

    // 删除方法
    @Modifying
    @Query("DELETE FROM DocumentVector v WHERE v.file.id = :fileId")
    void deleteByFileId(@Param("fileId") Long fileId);

    //批量插入
    @Modifying
    @Query(value = "INSERT INTO document_vectors "
            + "(content, file_id, knowledge_base_id, created_at, embedding, metadata) "
            + "VALUES "
            + "(:content, :fileId, :kbId, :createdAt, CAST(:embedding AS vector(1152)) , CAST(:metadata AS jsonb))",
            nativeQuery = true)
    void batchInsert(
            @Param("content") String content,
            @Param("fileId") Long fileId,
            @Param("kbId") Long kbId,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("embedding") String embedding,
            @Param("metadata") String metadata
    );
}
