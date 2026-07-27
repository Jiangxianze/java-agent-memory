package io.github.javaagentmemory.core.model;

import java.time.Instant;
import java.util.Objects;

public record ConversationMessage(
        MessageRole role,
        String content,
        Instant createdAt
) {
    public ConversationMessage {
        role = Objects.requireNonNull(role, "role is required");
        content = Objects.requireNonNull(content, "content is required").trim();
        if (content.isEmpty()) {
            throw new IllegalArgumentException("content must not be blank");
        }
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }
}
