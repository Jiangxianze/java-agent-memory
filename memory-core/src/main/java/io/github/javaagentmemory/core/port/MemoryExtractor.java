package io.github.javaagentmemory.core.port;

import io.github.javaagentmemory.core.model.AddMemoryCommand;
import io.github.javaagentmemory.core.model.ExtractedMemory;

import java.util.List;

public interface MemoryExtractor {
    List<ExtractedMemory> extract(AddMemoryCommand command);
}
