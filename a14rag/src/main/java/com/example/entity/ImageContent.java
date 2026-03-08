package com.example.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ImageContent {
    private byte[] imageData;
    private String ocrText;
    private String imageType;
    private Map<String, Object> metadata;
}
