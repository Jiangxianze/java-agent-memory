package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record SearchMemoryResult(
        UUID requestId,
        List<MemoryMatch> results,
        Instant completedAt
) {
    public SearchMemoryResult {
        requestId = requestId == null ? UUID.randomUUID() : requestId;
        results = List.copyOf(Objects.requireNonNull(results, "results are required"));
        completedAt = completedAt == null ? Instant.now() : completedAt;
    }
}
