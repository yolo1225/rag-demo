package com.example.demo.repository;

import com.example.demo.entity.File;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface FileRepository extends JpaRepository<File, Long> {
    List<File> findByKnowledgeBaseId(Long knowledgeBaseId);
    Optional<File> findByIdAndKnowledgeBaseId(Long id, Long knowledgeBaseId);
}