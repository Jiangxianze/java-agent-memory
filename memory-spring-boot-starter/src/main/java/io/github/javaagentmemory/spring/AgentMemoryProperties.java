package io.github.javaagentmemory.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("agent-memory")
public class AgentMemoryProperties {
    public enum Mode {
        EMBEDDED,
        DISTRIBUTED
    }

    public enum Extractor {
        HEURISTIC,
        SPRING_AI
    }

    public enum Embedding {
        HASHING,
        SPRING_AI
    }

    private Mode mode = Mode.EMBEDDED;
    private Extractor extractor = Extractor.HEURISTIC;
    private Embedding embedding = Embedding.HASHING;
    private int hashingDimensions = 384;
    private String redisPrefix = "jam:";
    private final Retrieval retrieval = new Retrieval();

    public Mode getMode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = mode;
    }

    public Extractor getExtractor() {
        return extractor;
    }

    public void setExtractor(Extractor extractor) {
        this.extractor = extractor;
    }

    public Embedding getEmbedding() {
        return embedding;
    }

    public void setEmbedding(Embedding embedding) {
        this.embedding = embedding;
    }

    public int getHashingDimensions() {
        return hashingDimensions;
    }

    public void setHashingDimensions(int hashingDimensions) {
        this.hashingDimensions = hashingDimensions;
    }

    public String getRedisPrefix() {
        return redisPrefix;
    }

    public void setRedisPrefix(String redisPrefix) {
        this.redisPrefix = redisPrefix;
    }

    public Retrieval getRetrieval() {
        return retrieval;
    }

    public static class Retrieval {
        private double semanticWeight = 0.55;
        private double keywordWeight = 0.15;
        private double entityWeight = 0.15;
        private double recencyWeight = 0.15;
        private double workingMemoryBoost = 0.10;
        private int candidateMultiplier = 4;
        private int graphCandidateLimit = 20;
        private Duration recencyHalfLife = Duration.ofDays(30);
        private Duration idempotencyTtl = Duration.ofHours(24);

        public double getSemanticWeight() {
            return semanticWeight;
        }

        public void setSemanticWeight(double semanticWeight) {
            this.semanticWeight = semanticWeight;
        }

        public double getKeywordWeight() {
            return keywordWeight;
        }

        public void setKeywordWeight(double keywordWeight) {
            this.keywordWeight = keywordWeight;
        }

        public double getEntityWeight() {
            return entityWeight;
        }

        public void setEntityWeight(double entityWeight) {
            this.entityWeight = entityWeight;
        }

        public double getRecencyWeight() {
            return recencyWeight;
        }

        public void setRecencyWeight(double recencyWeight) {
            this.recencyWeight = recencyWeight;
        }

        public double getWorkingMemoryBoost() {
            return workingMemoryBoost;
        }

        public void setWorkingMemoryBoost(double workingMemoryBoost) {
            this.workingMemoryBoost = workingMemoryBoost;
        }

        public int getCandidateMultiplier() {
            return candidateMultiplier;
        }

        public void setCandidateMultiplier(int candidateMultiplier) {
            this.candidateMultiplier = candidateMultiplier;
        }

        public int getGraphCandidateLimit() {
            return graphCandidateLimit;
        }

        public void setGraphCandidateLimit(int graphCandidateLimit) {
            this.graphCandidateLimit = graphCandidateLimit;
        }

        public Duration getRecencyHalfLife() {
            return recencyHalfLife;
        }

        public void setRecencyHalfLife(Duration recencyHalfLife) {
            this.recencyHalfLife = recencyHalfLife;
        }

        public Duration getIdempotencyTtl() {
            return idempotencyTtl;
        }

        public void setIdempotencyTtl(Duration idempotencyTtl) {
            this.idempotencyTtl = idempotencyTtl;
        }
    }
}
