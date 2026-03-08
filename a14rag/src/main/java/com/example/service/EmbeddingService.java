
package com.example.service;

import java.util.List;

public interface EmbeddingService {
    List<Double> generateEmbedding(String text) throws Exception;
    List<List<Double>> batchGenerateEmbeddings(List<String> texts) throws Exception;
}