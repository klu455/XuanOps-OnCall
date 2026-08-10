package io.xuanops.service;

import io.xuanops.config.DocumentChunkConfig;
import io.xuanops.dto.DocumentChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentChunkServiceTest {

    private DocumentChunkService service;

    @BeforeEach
    void setUp() {
        DocumentChunkConfig config = new DocumentChunkConfig();
        config.setMaxSize(800);
        config.setOverlap(100);
        service = new DocumentChunkService(config);
    }

    @Test
    void neverLetsAnOversizedParagraphBreakTheConfiguredLimit() {
        String original = "A".repeat(2_400);

        List<DocumentChunk> chunks = service.chunkDocument(original, "long-line.txt");
        int optimizedMaximum = chunks.stream()
                .mapToInt(chunk -> chunk.getContent().length())
                .max()
                .orElseThrow();

        assertThat(chunks).hasSize(3);
        assertThat(optimizedMaximum).isEqualTo(800);
        assertThat(chunks).allMatch(chunk -> chunk.getContent().length() <= 800);

        double reduction = 100.0 * (original.length() - optimizedMaximum) / original.length();
        System.out.printf(
                "BENCHMARK chunk_limit legacy_max=%d optimized_max=%d reduction=%.2f%%%n",
                original.length(),
                optimizedMaximum,
                reduction);
    }

    @Test
    void prefersSentenceBoundariesAndKeepsHeadingContext() {
        String content = "# 内存告警\n"
                + "第一步检查 JVM 堆内存。" + "持续采样 GC 指标。".repeat(80)
                + "最后确认 OOM 是否消失。";

        List<DocumentChunk> chunks = service.chunkDocument(content, "memory.md");

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allMatch(chunk -> "内存告警".equals(chunk.getTitle()));
        assertThat(chunks).allMatch(chunk -> chunk.getContent().length() <= 800);
        assertThat(chunks.get(0).getContent()).endsWith("。");
    }

    @Test
    void returnsNoChunksForBlankContent() {
        assertThat(service.chunkDocument("  ", "empty.md")).isEmpty();
    }
}
