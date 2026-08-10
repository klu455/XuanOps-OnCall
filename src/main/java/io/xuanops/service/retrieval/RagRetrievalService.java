package io.xuanops.service.retrieval;

import io.xuanops.config.RagRetrievalProperties;
import io.xuanops.service.VectorSearchService;
import io.xuanops.service.VectorSearchService.SearchResult;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 统一的 RAG 召回与重排入口。
 */
@Service
public class RagRetrievalService {

    private final VectorSearchService vectorSearchService;
    private final HybridReranker reranker;
    private final RagRetrievalProperties properties;

    public RagRetrievalService(
            VectorSearchService vectorSearchService,
            HybridReranker reranker,
            RagRetrievalProperties properties) {
        this.vectorSearchService = vectorSearchService;
        this.reranker = reranker;
        this.properties = properties;
    }

    public List<SearchResult> search(String query, int topK) {
        int safeTopK = Math.max(1, topK);
        int candidateCount = Math.min(
                properties.getMaxCandidates(),
                Math.max(safeTopK, safeTopK * properties.getCandidateMultiplier()));
        List<SearchResult> candidates =
                vectorSearchService.searchSimilarDocuments(query, candidateCount);
        return reranker.rerank(query, candidates, safeTopK, properties);
    }
}
