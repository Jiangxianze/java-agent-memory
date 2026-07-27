package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

public record SearchMemoryQuery(
        MemoryScope scope,
        String query,
        int topK,
        Set<MemoryType> types,
        Instant asOf,
        boolean includeWorking
) {
    public SearchMemoryQuery {
        scope = Objects.requireNonNull(scope, "scope is required");
        query = Objects.requireNonNull(query, "query is required").trim();
        if (query.isEmpty()) {
            throw new IllegalArgumentException("query must not be blank");
        }
        topK = topK <= 0 ? 5 : Math.min(topK, 100);
        types = types == null ? Set.of() : Set.copyOf(types);
        asOf = asOf == null ? Instant.now() : asOf;
    }
}
