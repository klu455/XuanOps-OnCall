package io.xuanops.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 混合检索参数。
 *
 * <p>Milvus 先召回候选文档，再融合向量距离、关键词覆盖率和结果多样性进行重排。</p>
 */
@Configuration
@ConfigurationProperties(prefix = "rag.retrieval")
public class RagRetrievalProperties {

    private int candidateMultiplier = 3;
    private int maxCandidates = 30;
    private double vectorWeight = 0.68;
    private double lexicalWeight = 0.32;
    private double diversityPenalty = 0.12;

    public int getCandidateMultiplier() {
        return candidateMultiplier;
    }

    public void setCandidateMultiplier(int candidateMultiplier) {
        this.candidateMultiplier = candidateMultiplier;
    }

    public int getMaxCandidates() {
        return maxCandidates;
    }

    public void setMaxCandidates(int maxCandidates) {
        this.maxCandidates = maxCandidates;
    }

    public double getVectorWeight() {
        return vectorWeight;
    }

    public void setVectorWeight(double vectorWeight) {
        this.vectorWeight = vectorWeight;
    }

    public double getLexicalWeight() {
        return lexicalWeight;
    }

    public void setLexicalWeight(double lexicalWeight) {
        this.lexicalWeight = lexicalWeight;
    }

    public double getDiversityPenalty() {
        return diversityPenalty;
    }

    public void setDiversityPenalty(double diversityPenalty) {
        this.diversityPenalty = diversityPenalty;
    }
}
