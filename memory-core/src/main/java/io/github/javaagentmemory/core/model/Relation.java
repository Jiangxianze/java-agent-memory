package io.github.javaagentmemory.core.model;

import java.util.Objects;

public record Relation(
        String source,
        String type,
        String target
) {
    public Relation {
        source = requireText(source, "source");
        type = requireText(type, "type");
        target = requireText(target, "target");
    }

    private static String requireText(String value, String name) {
        String normalized = Objects.requireNonNull(value, name + " is required").trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return normalized;
    }
}
