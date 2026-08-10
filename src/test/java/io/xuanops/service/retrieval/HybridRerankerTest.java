package io.xuanops.service.retrieval;

import io.xuanops.config.RagRetrievalProperties;
import io.xuanops.service.VectorSearchService.SearchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HybridRerankerTest {

    private HybridReranker reranker;
    private RagRetrievalProperties properties;

    @BeforeEach
    void setUp() {
        reranker = new HybridReranker();
        properties = new RagRetrievalProperties();
        properties.setVectorWeight(0.55);
        properties.setLexicalWeight(0.45);
        properties.setDiversityPenalty(0.20);
    }

    @Test
    void rescuesKeywordEvidenceWhenDenseNearestNeighborIsMisleading() {
        List<SearchResult> candidates = List.of(
                result("cpu", "CPU load threshold and traffic spike", 0.10f),
                result("memory", "JVM OOM 内存泄漏排查，需要分析堆转储和 Full GC", 0.14f),
                result("disk", "磁盘日志文件清理与扩容", 0.18f));

        List<SearchResult> ranked =
                reranker.rerank("JVM OOM 内存泄漏排查", candidates, 3, properties);

        assertThat(ranked.get(0).getId()).isEqualTo("memory");
        assertThat(ranked.get(0).getLexicalScore()).isGreaterThan(0.9);
        assertThat(ranked.get(0).getRetrievalReason()).contains("duplicatePenalty");
    }

    @Test
    void mmrPenaltyPreventsNearDuplicateResultsFromOccupyingAllSlots() {
        properties.setDiversityPenalty(0.45);
        List<SearchResult> candidates = List.of(
                result("memory-a", "OOM 内存泄漏，分析堆转储和 Full GC", 0.10f),
                result("memory-b", "OOM 内存泄漏，分析堆转储和 Full GC", 0.11f),
                result("memory-action", "OOM 内存泄漏处理：立即重启实例并限制流量，保留堆转储", 0.12f));

        List<SearchResult> ranked =
                reranker.rerank("OOM 内存泄漏处理", candidates, 2, properties);

        assertThat(ranked).extracting(SearchResult::getId)
                .contains("memory-a", "memory-action")
                .doesNotContain("memory-b");
    }

    @Test
    void producesStableBoundedScores() {
        List<SearchResult> candidates = List.of(
                result("a", "数据库慢查询 SQL 索引", 0.3f),
                result("b", "缓存命中率 Redis", 0.3f));

        List<SearchResult> ranked =
                reranker.rerank("数据库慢查询", candidates, 10, properties);

        assertThat(ranked).hasSize(2);
        assertThat(ranked).allMatch(result -> result.getVectorRelevance() >= 0.0);
        assertThat(ranked).allMatch(result -> result.getVectorRelevance() <= 1.0);
    }

    private SearchResult result(String id, String content, float distance) {
        SearchResult result = new SearchResult();
        result.setId(id);
        result.setContent(content);
        result.setScore(distance);
        result.setVectorDistance(distance);
        return result;
    }
}
