package io.github.javaagentmemory.core.model;

import java.util.Objects;

public record MemoryCandidate(
        MemoryRecord memory,
        double semanticScore,
        MemorySource source
) {
    public MemoryCandidate {
        memory = Objects.requireNonNull(memory, "memory is required");
        semanticScore = clamp(semanticScore);
        source = Objects.requireNonNull(source, "source is required");
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
