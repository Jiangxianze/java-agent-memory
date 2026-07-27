package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.port.WorkingMemoryStore;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryWorkingMemoryStore implements WorkingMemoryStore {
    private final ConcurrentMap<UUID, MemoryRecord> memories = new ConcurrentHashMap<>();

    @Override
    public void save(MemoryRecord memory) {
        memories.put(memory.id(), memory);
    }

    @Override
    public List<MemoryRecord> recent(MemoryScope scope, int limit, Instant asOf) {
        memories.entrySet().removeIf(entry -> entry.getValue().isExpired(asOf));
        return memories.values().stream()
                .filter(memory -> memory.scope().equals(scope))
                .filter(MemoryRecord::active)
                .filter(memory -> !memory.isExpired(asOf))
                .sorted(Comparator.comparing(MemoryRecord::occurredAt).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public Optional<MemoryRecord> findById(UUID memoryId) {
        return Optional.ofNullable(memories.get(memoryId));
    }

    @Override
    public void delete(UUID memoryId) {
        memories.remove(memoryId);
    }
}
