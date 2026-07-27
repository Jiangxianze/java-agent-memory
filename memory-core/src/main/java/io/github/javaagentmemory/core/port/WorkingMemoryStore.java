package io.github.javaagentmemory.core.port;

import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkingMemoryStore {
    void save(MemoryRecord memory);

    List<MemoryRecord> recent(MemoryScope scope, int limit, Instant asOf);

    Optional<MemoryRecord> findById(UUID memoryId);

    void delete(UUID memoryId);
}
