package io.github.javaagentmemory.core.port;

import io.github.javaagentmemory.core.model.MemoryCandidate;
import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.model.MemoryType;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface LongTermMemoryStore {
    void save(MemoryRecord memory);

    List<MemoryCandidate> search(MemoryScope scope, String query, Set<MemoryType> types, int limit);

    Optional<MemoryRecord> findById(UUID memoryId);

    List<MemoryRecord> findByIds(Collection<UUID> memoryIds);

    Optional<MemoryRecord> findActiveByKey(MemoryScope scope, String memoryKey);

    void delete(UUID memoryId);
}
