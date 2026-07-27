package io.github.javaagentmemory.store.redis;

import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.port.IdempotencyStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

public final class RedisIdempotencyStore implements IdempotencyStore {
    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final String prefix;

    public RedisIdempotencyStore(StringRedisTemplate redis, JsonMapper jsonMapper) {
        this(redis, jsonMapper, "jam:");
    }

    public RedisIdempotencyStore(
            StringRedisTemplate redis,
            JsonMapper jsonMapper,
            String prefix
    ) {
        this.redis = Objects.requireNonNull(redis, "redis is required");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper is required");
        this.prefix = Objects.requireNonNull(prefix, "prefix is required");
    }

    @Override
    public Optional<AddMemoryResult> get(MemoryScope scope, String key) {
        String json = redis.opsForValue().get(storageKey(scope, key));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(jsonMapper.readValue(json, AddMemoryResult.class));
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }

    @Override
    public void put(MemoryScope scope, String key, AddMemoryResult result, Duration ttl) {
        redis.opsForValue().set(
                storageKey(scope, key),
                jsonMapper.writeValueAsString(result),
                ttl);
    }

    private String storageKey(MemoryScope scope, String key) {
        return prefix + "idempotency:" + scope.stableKey() + ":" + key;
    }
}
