package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record ExtractedMemory(
        String memoryKey,
        MemoryType type,
        String content,
        Instant occurredAt,
        Set<String> entities,
        List<Relation> relations,
        Map<String, String> metadata
) {
    public ExtractedMemory {
        memoryKey = normalize(memoryKey);
        type = Objects.requireNonNull(type, "type is required");
        content = Objects.requireNonNull(content, "content is required").trim();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("content must not be blank");
        }
        occurredAt = occurredAt == null ? Instant.now() : occurredAt;
        entities = entities == null ? Set.of() : Set.copyOf(entities);
        relations = relations == null ? List.of() : List.copyOf(relations);
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
