package io.github.javaagentmemory.core;

import java.time.Duration;

public record MemoryEngineOptions(
        double semanticWeight,
        double keywordWeight,
        double entityWeight,
        double recencyWeight,
        double workingMemoryBoost,
        int candidateMultiplier,
        int graphCandidateLimit,
        Duration recencyHalfLife,
        Duration idempotencyTtl
) {
    public MemoryEngineOptions {
        if (!isValidWeight(semanticWeight)
                || !isValidWeight(keywordWeight)
                || !isValidWeight(entityWeight)
                || !isValidWeight(recencyWeight)
                || !Double.isFinite(workingMemoryBoost)
                || workingMemoryBoost < 0) {
            throw new IllegalArgumentException("Retrieval weights and boosts must be finite and non-negative");
        }
        double totalWeight = semanticWeight + keywordWeight + entityWeight + recencyWeight;
        if (Math.abs(totalWeight - 1.0) > 0.0001) {
            throw new IllegalArgumentException("Retrieval weights must add up to 1.0");
        }
        if (candidateMultiplier < 1 || graphCandidateLimit < 0) {
            throw new IllegalArgumentException("Candidate limits must be non-negative");
        }
        if (recencyHalfLife == null || recencyHalfLife.isZero() || recencyHalfLife.isNegative()) {
            throw new IllegalArgumentException("recencyHalfLife must be positive");
        }
        if (idempotencyTtl == null || idempotencyTtl.isZero() || idempotencyTtl.isNegative()) {
            throw new IllegalArgumentException("idempotencyTtl must be positive");
        }
    }

    private static boolean isValidWeight(double value) {
        return Double.isFinite(value) && value >= 0;
    }

    public static MemoryEngineOptions defaults() {
        return new MemoryEngineOptions(
                0.55,
                0.15,
                0.15,
                0.15,
                0.10,
                4,
                20,
                Duration.ofDays(30),
                Duration.ofHours(24));
    }
}
