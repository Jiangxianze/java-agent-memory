package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record AddMemoryResult(
        UUID requestId,
        List<MemoryWriteResult> results,
        Instant completedAt
) {
    public AddMemoryResult {
        requestId = requestId == null ? UUID.randomUUID() : requestId;
        results = List.copyOf(Objects.requireNonNull(results, "results are required"));
        completedAt = completedAt == null ? Instant.now() : completedAt;
    }
}
