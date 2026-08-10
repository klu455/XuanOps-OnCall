package io.xuanops.service.retrieval;

import io.xuanops.config.RagRetrievalProperties;
import io.xuanops.service.VectorSearchService.SearchResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 可解释的混合重排器。
 *
 * <p>把 Milvus 的 L2 距离归一化为相关度，与中英文关键词覆盖率融合，并使用简化 MMR
 * 惩罚内容高度重复的候选项。每个结果都会携带各项分数，便于排障和参数调优。</p>
 */
@Component
public class HybridReranker {

    private static final Pattern ASCII_TERM = Pattern.compile("[a-z0-9][a-z0-9_.-]*");
    private static final Pattern CJK_SEQUENCE = Pattern.compile("[\\p{IsHan}]+");

    public List<SearchResult> rerank(
            String query,
            List<SearchResult> candidates,
            int topK,
            RagRetrievalProperties properties) {
        if (candidates == null || candidates.isEmpty() || topK <= 0) {
            return List.of();
        }

        double minDistance = candidates.stream()
                .mapToDouble(SearchResult::getVectorDistance)
                .min()
                .orElse(0.0);
        double maxDistance = candidates.stream()
                .mapToDouble(SearchResult::getVectorDistance)
                .max()
                .orElse(minDistance);

        List<ScoredCandidate> remaining = new ArrayList<>();
        for (int index = 0; index < candidates.size(); index++) {
            SearchResult candidate = candidates.get(index);
            double vectorRelevance = normalizeDistance(
                    candidate.getVectorDistance(), minDistance, maxDistance);
            double lexicalScore = calculateLexicalScore(query, candidate.getContent());
            double baseScore = properties.getVectorWeight() * vectorRelevance
                    + properties.getLexicalWeight() * lexicalScore;

            candidate.setVectorRelevance(round(vectorRelevance));
            candidate.setLexicalScore(round(lexicalScore));
            remaining.add(new ScoredCandidate(candidate, baseScore, index, terms(candidate.getContent())));
        }

        List<ScoredCandidate> selected = new ArrayList<>();
        int resultSize = Math.min(topK, candidates.size());
        while (selected.size() < resultSize) {
            ScoredCandidate best = remaining.stream()
                    .max(Comparator
                            .comparingDouble((ScoredCandidate candidate) ->
                                    candidate.mmrScore(selected, properties.getDiversityPenalty()))
                            .thenComparingInt(candidate -> -candidate.originalIndex))
                    .orElseThrow();

            double diversity = best.maxSimilarity(selected);
            double finalScore = best.baseScore - properties.getDiversityPenalty() * diversity;
            best.result.setRerankScore(round(finalScore));
            best.result.setRetrievalReason(String.format(
                    Locale.ROOT,
                    "vector=%.4f, lexical=%.4f, duplicatePenalty=%.4f",
                    best.result.getVectorRelevance(),
                    best.result.getLexicalScore(),
                    round(properties.getDiversityPenalty() * diversity)));
            selected.add(best);
            remaining.remove(best);
        }

        return selected.stream().map(candidate -> candidate.result).toList();
    }

    /**
     * 对中文使用单字和双字片段，对英文/数字使用词项，避免引入重量级分词依赖。
     */
    public double calculateLexicalScore(String query, String content) {
        return calculateLexicalScore(analyzeTerms(query), analyzeTerms(content));
    }

    public double calculateLexicalScore(Set<String> queryTerms, Set<String> contentTerms) {
        if (queryTerms.isEmpty()) {
            return 0.0;
        }
        long matches = queryTerms.stream().filter(contentTerms::contains).count();
        return (double) matches / queryTerms.size();
    }

    public Set<String> analyzeTerms(String text) {
        return Set.copyOf(terms(text));
    }

    private static double normalizeDistance(double distance, double minDistance, double maxDistance) {
        if (Double.compare(minDistance, maxDistance) == 0) {
            return 1.0;
        }
        double normalized = 1.0 - ((distance - minDistance) / (maxDistance - minDistance));
        return Math.max(0.0, Math.min(1.0, normalized));
    }

    private static Set<String> terms(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }

        String normalized = text.toLowerCase(Locale.ROOT);
        Set<String> terms = new LinkedHashSet<>();

        Matcher asciiMatcher = ASCII_TERM.matcher(normalized);
        while (asciiMatcher.find()) {
            String term = asciiMatcher.group();
            if (term.length() >= 2) {
                terms.add(term);
            }
        }

        Matcher cjkMatcher = CJK_SEQUENCE.matcher(normalized);
        while (cjkMatcher.find()) {
            String sequence = cjkMatcher.group();
            for (int i = 0; i < sequence.length(); i++) {
                terms.add(sequence.substring(i, i + 1));
                if (i + 1 < sequence.length()) {
                    terms.add(sequence.substring(i, i + 2));
                }
            }
        }
        return terms;
    }

    private static double jaccard(Set<String> left, Set<String> right) {
        if (left.isEmpty() && right.isEmpty()) {
            return 1.0;
        }
        long intersection = left.stream().filter(right::contains).count();
        int union = left.size() + right.size() - (int) intersection;
        return union == 0 ? 0.0 : (double) intersection / union;
    }

    private static double round(double value) {
        return Math.round(value * 10_000.0) / 10_000.0;
    }

    private static final class ScoredCandidate {
        private final SearchResult result;
        private final double baseScore;
        private final int originalIndex;
        private final Set<String> terms;

        private ScoredCandidate(
                SearchResult result,
                double baseScore,
                int originalIndex,
                Set<String> terms) {
            this.result = result;
            this.baseScore = baseScore;
            this.originalIndex = originalIndex;
            this.terms = terms;
        }

        private double mmrScore(List<ScoredCandidate> selected, double diversityPenalty) {
            return baseScore - diversityPenalty * maxSimilarity(selected);
        }

        private double maxSimilarity(List<ScoredCandidate> selected) {
            return selected.stream()
                    .mapToDouble(candidate -> jaccard(terms, candidate.terms))
                    .max()
                    .orElse(0.0);
        }
    }
}
