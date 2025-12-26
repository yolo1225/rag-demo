package com.example.demo.entity;

public enum ChunkingMethod {
    RECURSIVE("RECURSIVE", "递归字符分块"),
    PARENT_CHILD("PARENT_CHILD", "父子模式分块"),
    AI("AI", "AI智能分块");
    
    private final String code;
    private final String description;
    
    ChunkingMethod(String code, String description) {
        this.code = code;
        this.description = description;
    }
    
    public String getCode() {
        return code;
    }
    
    public String getDescription() {
        return description;
    }
    
    public static boolean isValid(String method) {
        if (method == null) {
            return false;
        }
        for (ChunkingMethod chunkingMethod : values()) {
            if (chunkingMethod.code.equalsIgnoreCase(method)) {
                return true;
            }
        }
        return false;
    }
    
    public static ChunkingMethod fromString(String method) {
        if (method == null) {
            return RECURSIVE;
        }
        for (ChunkingMethod chunkingMethod : values()) {
            if (chunkingMethod.code.equalsIgnoreCase(method)) {
                return chunkingMethod;
            }
        }
        return RECURSIVE; // 默认返回递归分块
    }
}