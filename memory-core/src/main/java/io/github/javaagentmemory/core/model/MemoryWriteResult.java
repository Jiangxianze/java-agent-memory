package io.github.javaagentmemory.core.model;

import java.util.UUID;

public record MemoryWriteResult(
        UUID memoryId,
        MemoryWriteStatus status,
        UUID supersededMemoryId,
        String content
) {
}
