package io.github.javaagentmemory.core.model;

import java.util.Objects;

public record MemoryMatch(
        MemoryRecord memory,
        MemorySource source,
        ScoreBreakdown score
) {
    public MemoryMatch {
        memory = Objects.requireNonNull(memory, "memory is required");
        source = Objects.requireNonNull(source, "source is required");
        score = Objects.requireNonNull(score, "score is required");
    }
}
