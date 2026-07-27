package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.model.MemoryEvent;
import io.github.javaagentmemory.core.port.MemoryEventStore;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class InMemoryMemoryEventStore implements MemoryEventStore {
    private final ConcurrentMap<UUID, List<MemoryEvent>> events = new ConcurrentHashMap<>();

    @Override
    public void append(MemoryEvent event) {
        if (event.memoryId() == null) {
            return;
        }
        events.computeIfAbsent(event.memoryId(), ignored -> new CopyOnWriteArrayList<>())
                .add(event);
    }

    @Override
    public List<MemoryEvent> history(UUID memoryId) {
        return events.getOrDefault(memoryId, List.of()).stream()
                .sorted(Comparator.comparing(MemoryEvent::occurredAt))
                .toList();
    }
}
