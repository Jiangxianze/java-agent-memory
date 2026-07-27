package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.port.IdempotencyStore;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class InMemoryIdempotencyStore implements IdempotencyStore {
    private final ConcurrentMap<String, Entry> entries = new ConcurrentHashMap<>();

    @Override
    public Optional<AddMemoryResult> get(MemoryScope scope, String key) {
        String storageKey = storageKey(scope, key);
        Entry entry = entries.get(storageKey);
        if (entry == null) {
            return Optional.empty();
        }
        if (!entry.expiresAt().isAfter(Instant.now())) {
            entries.remove(storageKey);
            return Optional.empty();
        }
        return Optional.of(entry.result());
    }

    @Override
    public void put(MemoryScope scope, String key, AddMemoryResult result, Duration ttl) {
        entries.put(storageKey(scope, key), new Entry(result, Instant.now().plus(ttl)));
    }

    private static String storageKey(MemoryScope scope, String key) {
        return scope.stableKey() + ":" + key;
    }

    private record Entry(AddMemoryResult result, Instant expiresAt) {
    }
}
