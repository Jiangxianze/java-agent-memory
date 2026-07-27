package io.github.javaagentmemory.store.redis;

import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.port.EntityGraphStore;
import io.github.javaagentmemory.core.util.TextSignals;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class RedisEntityGraphStore implements EntityGraphStore {
    private final StringRedisTemplate redis;
    private final String prefix;

    public RedisEntityGraphStore(StringRedisTemplate redis) {
        this(redis, "jam:");
    }

    public RedisEntityGraphStore(StringRedisTemplate redis, String prefix) {
        this.redis = Objects.requireNonNull(redis, "redis is required");
        this.prefix = Objects.requireNonNull(prefix, "prefix is required");
    }

    @Override
    public void link(MemoryRecord memory) {
        Set<String> entities = new HashSet<>(memory.entities());
        memory.relations().forEach(relation -> {
            entities.add(relation.source());
            entities.add(relation.target());
        });

        String reverseKey = reverseKey(memory.id());
        for (String entity : entities) {
            String entityKey = entityKey(memory.scope(), entity);
            redis.opsForSet().add(entityKey, memory.id().toString());
            redis.opsForSet().add(reverseKey, entityKey);
            redis.expire(entityKey, Duration.ofDays(3650));
        }
        redis.expire(reverseKey, Duration.ofDays(3650));
    }

    @Override
    public Set<UUID> relatedMemoryIds(MemoryScope scope, Set<String> entities, int limit) {
        Set<UUID> result = new HashSet<>();
        for (String entity : entities) {
            Set<String> members = redis.opsForSet().members(entityKey(scope, entity));
            if (members != null) {
                members.stream().map(UUID::fromString).forEach(result::add);
            }
            if (result.size() >= limit) {
                break;
            }
        }
        return result.stream().limit(limit).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    @Override
    public void unlink(UUID memoryId) {
        String reverseKey = reverseKey(memoryId);
        Set<String> entityKeys = redis.opsForSet().members(reverseKey);
        if (entityKeys != null) {
            entityKeys.forEach(key -> redis.opsForSet().remove(key, memoryId.toString()));
        }
        redis.delete(reverseKey);
    }

    private String entityKey(MemoryScope scope, String entity) {
        return prefix + "graph:" + scope.stableKey() + ":" + TextSignals.normalize(entity);
    }

    private String reverseKey(UUID memoryId) {
        return prefix + "graph:memory:" + memoryId;
    }
}
