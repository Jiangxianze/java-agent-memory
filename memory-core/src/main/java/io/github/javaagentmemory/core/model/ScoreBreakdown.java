package io.github.javaagentmemory.core.model;

import java.util.Set;

public record ScoreBreakdown(
        double semantic,
        double keyword,
        double entity,
        double recency,
        double workingMemoryBoost,
        double finalScore,
        Set<String> matchedEntities
) {
    public ScoreBreakdown {
        matchedEntities = matchedEntities == null ? Set.of() : Set.copyOf(matchedEntities);
    }
}
