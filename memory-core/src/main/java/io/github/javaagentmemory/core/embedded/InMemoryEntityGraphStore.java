package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.port.EntityGraphStore;
import io.github.javaagentmemory.core.util.TextSignals;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryEntityGraphStore implements EntityGraphStore {
    private final ConcurrentMap<String, Set<UUID>> entityIndex = new ConcurrentHashMap<>();
    private final ConcurrentMap<UUID, Set<String>> reverseIndex = new ConcurrentHashMap<>();

    @Override
    public void link(MemoryRecord memory) {
        Set<String> keys = new HashSet<>();
        for (String entity : memory.entities()) {
            String key = key(memory.scope(), entity);
            entityIndex.computeIfAbsent(key, ignored -> ConcurrentHashMap.newKeySet())
                    .add(memory.id());
            keys.add(key);
        }
        reverseIndex.put(memory.id(), Set.copyOf(keys));
    }

    @Override
    public Set<UUID> relatedMemoryIds(MemoryScope scope, Set<String> entities, int limit) {
        Set<UUID> result = new HashSet<>();
        for (String entity : entities) {
            result.addAll(entityIndex.getOrDefault(key(scope, entity), Set.of()));
            if (result.size() >= limit) {
                break;
            }
        }
        return result.stream().limit(limit).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public void unlink(UUID memoryId) {
        for (String key : reverseIndex.getOrDefault(memoryId, Set.of())) {
            Set<UUID> ids = entityIndex.get(key);
            if (ids != null) {
                ids.remove(memoryId);
            }
        }
        reverseIndex.remove(memoryId);
    }

    private static String key(MemoryScope scope, String entity) {
        return scope.stableKey() + ":" + TextSignals.normalize(entity);
    }
}
