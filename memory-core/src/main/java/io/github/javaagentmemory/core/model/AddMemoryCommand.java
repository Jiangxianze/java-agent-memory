package io.github.javaagentmemory.core.model;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record AddMemoryCommand(
        MemoryScope scope,
        String content,
        List<ConversationMessage> messages,
        MemoryType type,
        WriteStrategy strategy,
        String memoryKey,
        Map<String, String> metadata,
        Duration workingTtl,
        String idempotencyKey
) {
    public AddMemoryCommand {
        scope = Objects.requireNonNull(scope, "scope is required");
        content = normalize(content);
        messages = messages == null ? List.of() : List.copyOf(messages);
        if (content == null && messages.isEmpty()) {
            throw new IllegalArgumentException("content or messages is required");
        }
        type = type == null ? MemoryType.SEMANTIC : type;
        strategy = strategy == null ? WriteStrategy.APPEND_ONLY : strategy;
        memoryKey = normalize(memoryKey);
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        workingTtl = workingTtl == null ? Duration.ofHours(2) : workingTtl;
        if (workingTtl.isNegative() || workingTtl.isZero()) {
            throw new IllegalArgumentException("workingTtl must be positive");
        }
        idempotencyKey = normalize(idempotencyKey);
    }

    public String inputText() {
        if (content != null) {
            return content;
        }
        return messages.stream()
                .map(message -> message.role() + ": " + message.content())
                .reduce((left, right) -> left + "\n" + right)
                .orElseThrow();
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
