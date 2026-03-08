package com.example.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class File {

    private String id;

    private String kbId;

    private String fileName;
    private String type;
    private String status;
    private String filePath;
    private Long size;
    private Integer chunkCount=0;
    private Integer processedChunks=0;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String chunkingMethod = "RECURSIVE";
}
