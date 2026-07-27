package io.github.javaagentmemory.store.redis;

import io.github.javaagentmemory.core.model.MemoryEvent;
import io.github.javaagentmemory.core.port.MemoryEventStore;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class RedisMemoryEventStore implements MemoryEventStore {
    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;
    private final String prefix;
    private final Duration historyTtl;

    public RedisMemoryEventStore(StringRedisTemplate redis, JsonMapper jsonMapper) {
        this(redis, jsonMapper, "jam:", Duration.ofDays(365));
    }

    public RedisMemoryEventStore(
            StringRedisTemplate redis,
            JsonMapper jsonMapper,
            String prefix,
            Duration historyTtl
    ) {
        this.redis = Objects.requireNonNull(redis, "redis is required");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper is required");
        this.prefix = Objects.requireNonNull(prefix, "prefix is required");
        this.historyTtl = Objects.requireNonNull(historyTtl, "historyTtl is required");
    }

    @Override
    public void append(MemoryEvent event) {
        Map<String, String> streamFields = new LinkedHashMap<>();
        streamFields.put("eventId", event.id().toString());
        streamFields.put("type", event.type().name());
        streamFields.put("memoryId", event.memoryId() == null ? "" : event.memoryId().toString());
        streamFields.put("scope", event.scope().stableKey());
        streamFields.put("occurredAt", event.occurredAt().toString());
        streamFields.put("details", jsonMapper.writeValueAsString(event.details()));
        redis.opsForStream().add(
                StreamRecords.string(streamFields).withStreamKey(prefix + "events"));

        if (event.memoryId() != null) {
            String historyKey = historyKey(event.memoryId());
            redis.opsForList().rightPush(historyKey, jsonMapper.writeValueAsString(event));
            redis.expire(historyKey, historyTtl);
        }
    }

    @Override
    public List<MemoryEvent> history(UUID memoryId) {
        List<String> serialized = redis.opsForList().range(historyKey(memoryId), 0, -1);
        if (serialized == null || serialized.isEmpty()) {
            return List.of();
        }
        List<MemoryEvent> events = new ArrayList<>();
        for (String json : serialized) {
            try {
                events.add(jsonMapper.readValue(json, MemoryEvent.class));
            } catch (RuntimeException ignored) {
                // A corrupt audit entry should not prevent the remaining history from being returned.
            }
        }
        return List.copyOf(events);
    }

    private String historyKey(UUID memoryId) {
        return prefix + "history:" + memoryId;
    }
}
