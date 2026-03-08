-- 启用pgvector扩展
CREATE EXTENSION IF NOT EXISTS vector;

-- 创建用户表
CREATE TABLE IF NOT EXISTS users (
    id bigserial PRIMARY KEY,
    username varchar(500) UNIQUE NOT NULL,
    password varchar(500) NOT NULL,
    name varchar(500) NULL,
    email varchar(500) NULL,
    role varchar(200) NULL,
    created_at timestamp NULL,
    updated_at timestamp NULL
);

-- 插入默认管理员用户
INSERT INTO users (id, username, password, name, email, role, created_at, updated_at)
VALUES (1, 'admin', '123456', 'zhangsan', null, 'super', localtimestamp, localtimestamp)
ON CONFLICT (id) DO NOTHING;

-- 创建知识库表
CREATE TABLE IF NOT EXISTS knowledge_bases (
    id varchar(36) PRIMARY KEY,
    name varchar(255) NOT NULL,
    description text NULL,
    created_by bigint REFERENCES users(id) ON DELETE CASCADE,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP
);

-- 创建文件表
CREATE TABLE IF NOT EXISTS files (
    id varchar(36) PRIMARY KEY,
    kb_id varchar(36) REFERENCES knowledge_bases(id) ON DELETE CASCADE,
    file_name varchar(255) NOT NULL,
    file_path varchar(512) NULL,
    size bigint NULL,
    type varchar(100) NULL,
    status varchar(20) DEFAULT 'pending',
    chunk_count int DEFAULT 0,
    processed_chunks int DEFAULT 0,
    chunking_method varchar(50) NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP
);

-- 创建文件分块表
CREATE TABLE IF NOT EXISTS file_chunks (
    id varchar(36) PRIMARY KEY,
    file_id varchar(36) REFERENCES files(id) ON DELETE CASCADE,
    chunk_index int NOT NULL,
    content text NOT NULL,
    metadata json NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP
);

-- 创建向量存储表
CREATE TABLE IF NOT EXISTS vector_store (
    id varchar(36) PRIMARY KEY,
    chunk_id varchar(36) REFERENCES file_chunks(id) ON DELETE CASCADE,
    embedding vector(1024) NOT NULL,
    created_at timestamp DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp DEFAULT CURRENT_TIMESTAMP
);

-- 创建向量索引（用于相似度搜索）
CREATE INDEX IF NOT EXISTS idx_vector_store_embedding ON vector_store USING ivfflat (embedding vector_cosine_ops);

-- 创建其他索引
CREATE INDEX IF NOT EXISTS idx_files_kb_id ON files(kb_id);
CREATE INDEX IF NOT EXISTS idx_file_chunks_file_id ON file_chunks(file_id);
CREATE INDEX IF NOT EXISTS idx_vector_store_chunk_id ON vector_store(chunk_id);
