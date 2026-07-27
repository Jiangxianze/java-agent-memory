package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record MemoryRecord(
        UUID id,
        MemoryScope scope,
        String memoryKey,
        MemoryType type,
        String content,
        Map<String, String> metadata,
        Set<String> entities,
        List<Relation> relations,
        Instant occurredAt,
        Instant createdAt,
        Instant expiresAt,
        UUID supersedesId,
        boolean active
) {
    public MemoryRecord {
        id = Objects.requireNonNull(id, "id is required");
        scope = Objects.requireNonNull(scope, "scope is required");
        memoryKey = normalize(memoryKey);
        type = Objects.requireNonNull(type, "type is required");
        content = Objects.requireNonNull(content, "content is required").trim();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("content must not be blank");
        }
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        entities = entities == null ? Set.of() : Set.copyOf(entities);
        relations = relations == null ? List.of() : List.copyOf(relations);
        occurredAt = occurredAt == null ? Instant.now() : occurredAt;
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public boolean isExpired(Instant at) {
        return expiresAt != null && !expiresAt.isAfter(at);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
