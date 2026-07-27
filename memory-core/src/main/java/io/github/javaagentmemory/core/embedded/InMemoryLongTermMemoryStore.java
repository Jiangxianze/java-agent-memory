package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.model.MemoryCandidate;
import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.model.MemorySource;
import io.github.javaagentmemory.core.model.MemoryType;
import io.github.javaagentmemory.core.port.EmbeddingProvider;
import io.github.javaagentmemory.core.port.LongTermMemoryStore;
import io.github.javaagentmemory.core.util.VectorMath;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryLongTermMemoryStore implements LongTermMemoryStore {
    private final EmbeddingProvider embeddingProvider;
    private final ConcurrentMap<UUID, StoredMemory> memories = new ConcurrentHashMap<>();

    public InMemoryLongTermMemoryStore(EmbeddingProvider embeddingProvider) {
        this.embeddingProvider = embeddingProvider;
    }

    @Override
    public void save(MemoryRecord memory) {
        memories.put(memory.id(), new StoredMemory(memory, embeddingProvider.embed(memory.content())));
    }

    @Override
    public List<MemoryCandidate> search(
            MemoryScope scope,
            String query,
            Set<MemoryType> types,
            int limit
    ) {
        float[] queryEmbedding = embeddingProvider.embed(query);
        Instant now = Instant.now();
        return memories.values().stream()
                .filter(stored -> stored.memory().scope().equals(scope))
                .filter(stored -> stored.memory().active())
                .filter(stored -> !stored.memory().isExpired(now))
                .filter(stored -> types.isEmpty() || types.contains(stored.memory().type()))
                .map(stored -> new MemoryCandidate(
                        stored.memory(),
                        VectorMath.cosine(queryEmbedding, stored.embedding()),
                        MemorySource.LONG_TERM))
                .sorted(Comparator.comparingDouble(MemoryCandidate::semanticScore).reversed())
                .limit(limit)
                .toList();
    }

    @Override
    public Optional<MemoryRecord> findById(UUID memoryId) {
        return Optional.ofNullable(memories.get(memoryId)).map(StoredMemory::memory);
    }

    @Override
    public List<MemoryRecord> findByIds(Collection<UUID> memoryIds) {
        return memoryIds.stream()
                .map(memories::get)
                .filter(java.util.Objects::nonNull)
                .map(StoredMemory::memory)
                .toList();
    }

    @Override
    public Optional<MemoryRecord> findActiveByKey(MemoryScope scope, String memoryKey) {
        return memories.values().stream()
                .map(StoredMemory::memory)
                .filter(memory -> memory.scope().equals(scope))
                .filter(MemoryRecord::active)
                .filter(memory -> memoryKey.equals(memory.memoryKey()))
                .max(Comparator.comparing(MemoryRecord::createdAt));
    }

    @Override
    public void delete(UUID memoryId) {
        memories.remove(memoryId);
    }

    private record StoredMemory(MemoryRecord memory, float[] embedding) {
    }
}
