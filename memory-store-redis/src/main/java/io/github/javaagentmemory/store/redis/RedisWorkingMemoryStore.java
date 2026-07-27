package io.github.javaagentmemory.store.redis;

import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.port.WorkingMemoryStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class RedisWorkingMemoryStore implements WorkingMemoryStore {
    private static final Duration MINIMUM_INDEX_TTL = Duration.ofDays(31);
    private static final int MAX_INDEX_SCAN = 10_000;

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final String prefix;

    public RedisWorkingMemoryStore(StringRedisTemplate redis, JsonMapper jsonMapper) {
        this(redis, jsonMapper, "jam:");
    }

    public RedisWorkingMemoryStore(
            StringRedisTemplate redis,
            JsonMapper jsonMapper,
            String prefix
    ) {
        this.redis = Objects.requireNonNull(redis, "redis is required");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper is required");
        this.prefix = Objects.requireNonNull(prefix, "prefix is required");
    }

    @Override
    public void save(MemoryRecord memory) {
        Duration ttl = ttl(memory);
        redis.opsForValue().set(memoryKey(memory.id()), jsonMapper.writeValueAsString(memory), ttl);
        String indexKey = scopeIndex(memory.scope());
        redis.opsForZSet().add(indexKey, memory.id().toString(), memory.occurredAt().toEpochMilli());
        extendIndexTtl(indexKey, ttl);
    }

    @Override
    public List<MemoryRecord> recent(MemoryScope scope, int limit, Instant asOf) {
        String indexKey = scopeIndex(scope);
        List<MemoryRecord> memories = new ArrayList<>();
        List<String> staleIds = new ArrayList<>();
        int pageSize = Math.max(50, limit * 2);
        long offset = 0;
        int scanned = 0;
        while (memories.size() < limit && scanned < MAX_INDEX_SCAN) {
            Set<String> ids = redis.opsForZSet().reverseRange(
                    indexKey,
                    offset,
                    offset + pageSize - 1L);
            if (ids == null || ids.isEmpty()) {
                break;
            }
            for (String id : ids) {
                Optional<MemoryRecord> memory = findSafely(id);
                if (memory.isEmpty()
                        || !memory.get().scope().equals(scope)
                        || !memory.get().active()
                        || memory.get().isExpired(asOf)) {
                    staleIds.add(id);
                    continue;
                }
                memories.add(memory.get());
                if (memories.size() == limit) {
                    break;
                }
            }
            scanned += ids.size();
            offset += ids.size();
            if (ids.size() < pageSize) {
                break;
            }
        }
        if (!staleIds.isEmpty()) {
            redis.opsForZSet().remove(indexKey, staleIds.toArray());
        }
        return List.copyOf(memories);
    }

    @Override
    public Optional<MemoryRecord> findById(UUID memoryId) {
        String json = redis.opsForValue().get(memoryKey(memoryId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(jsonMapper.readValue(json, MemoryRecord.class));
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }

    @Override
    public void delete(UUID memoryId) {
        findById(memoryId).ifPresent(memory ->
                redis.opsForZSet().remove(scopeIndex(memory.scope()), memoryId.toString()));
        redis.delete(memoryKey(memoryId));
    }

    private Optional<MemoryRecord> findSafely(String memoryId) {
        try {
            return findById(UUID.fromString(memoryId));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private void extendIndexTtl(String indexKey, Duration memoryTtl) {
        Duration desired = memoryTtl.plus(Duration.ofMinutes(5));
        if (desired.compareTo(MINIMUM_INDEX_TTL) < 0) {
            desired = MINIMUM_INDEX_TTL;
        }
        Long currentMillis = redis.getExpire(indexKey, TimeUnit.MILLISECONDS);
        if (currentMillis == null
                || currentMillis == -2
                || (currentMillis >= 0 && currentMillis < desired.toMillis())) {
            redis.expire(indexKey, desired);
        }
    }

    private Duration ttl(MemoryRecord memory) {
        if (memory.expiresAt() == null) {
            return Duration.ofHours(2);
        }
        Duration ttl = Duration.between(Instant.now(), memory.expiresAt());
        return ttl.isNegative() || ttl.isZero() ? Duration.ofSeconds(1) : ttl;
    }

    private String memoryKey(UUID memoryId) {
        return prefix + "working:item:" + memoryId;
    }

    private String scopeIndex(MemoryScope scope) {
        return prefix + "working:scope:" + scope.stableKey();
    }
}
