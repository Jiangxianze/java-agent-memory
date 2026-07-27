package io.github.javaagentmemory.core.port;

import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.MemoryScope;

import java.time.Duration;
import java.util.Optional;

public interface IdempotencyStore {
    Optional<AddMemoryResult> get(MemoryScope scope, String key);

    void put(MemoryScope scope, String key, AddMemoryResult result, Duration ttl);
}
