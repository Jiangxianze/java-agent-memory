package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record MemoryEvent(
        UUID id,
        MemoryEventType type,
        UUID memoryId,
        MemoryScope scope,
        Map<String, String> details,
        Instant occurredAt
) {
    public MemoryEvent {
        id = id == null ? UUID.randomUUID() : id;
        type = Objects.requireNonNull(type, "type is required");
        scope = Objects.requireNonNull(scope, "scope is required");
        details = details == null ? Map.of() : Map.copyOf(details);
        occurredAt = occurredAt == null ? Instant.now() : occurredAt;
    }
}
