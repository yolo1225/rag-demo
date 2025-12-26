package com.example.demo.repository;

import com.example.demo.entity.KnowledgeBase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KnowledgeBaseRepository extends JpaRepository<KnowledgeBase, Long> {
    // 关联查询创建者，避免后续访问 createdBy 时触发 N+1 查询/懒加载异常
    @Query("select kb from KnowledgeBase kb left join fetch kb.createdBy order by kb.createdAt desc")
    List<KnowledgeBase> findAllWithCreator();

    // 普通用户：仅查询自己创建的知识库，并同时拉取创建者信息
    @Query("select kb from KnowledgeBase kb left join fetch kb.createdBy where kb.createdBy.id = :userId order by kb.createdAt desc")
    List<KnowledgeBase> findAllByCreatedByIdWithCreator(@Param("userId") Long userId);

    // 单个知识库：带上创建者信息用于权限判断与展示
    @Query("select kb from KnowledgeBase kb left join fetch kb.createdBy where kb.id = :id")
    Optional<KnowledgeBase> findByIdWithCreator(@Param("id") Long id);

    // 历史遗留数据：早期未记录创建者的知识库（启动时会统一归属给 admin）
    List<KnowledgeBase> findByCreatedByIsNull();
}
