package io.github.javaagentmemory.core;

import io.github.javaagentmemory.core.model.AddMemoryCommand;
import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.MemoryEvent;
import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.SearchMemoryQuery;
import io.github.javaagentmemory.core.model.SearchMemoryResult;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgentMemory {
    AddMemoryResult add(AddMemoryCommand command);

    SearchMemoryResult search(SearchMemoryQuery query);

    Optional<MemoryRecord> get(UUID memoryId);

    List<MemoryEvent> history(UUID memoryId);

    boolean delete(UUID memoryId);
}
