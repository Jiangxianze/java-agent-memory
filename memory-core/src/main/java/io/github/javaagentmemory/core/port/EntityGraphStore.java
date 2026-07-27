package io.github.javaagentmemory.core.port;

import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;

import java.util.Set;
import java.util.UUID;

public interface EntityGraphStore {
    void link(MemoryRecord memory);

    Set<UUID> relatedMemoryIds(MemoryScope scope, Set<String> entities, int limit);

    void unlink(UUID memoryId);
}
