package io.github.javaagentmemory.core.port;

import io.github.javaagentmemory.core.model.MemoryEvent;

import java.util.List;
import java.util.UUID;

public interface MemoryEventStore {
    void append(MemoryEvent event);

    List<MemoryEvent> history(UUID memoryId);
}
