package com.example.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class FileContent {
    private String textContent;
    private List<ImageContent> imageContents;
    private Map<String, Object> metadata;
}
