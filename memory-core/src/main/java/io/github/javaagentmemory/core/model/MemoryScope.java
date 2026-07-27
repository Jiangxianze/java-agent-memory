package io.github.javaagentmemory.core.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

public record MemoryScope(
        String tenantId,
        String userId,
        String agentId,
        String sessionId
) {
    public MemoryScope {
        tenantId = normalize(tenantId);
        userId = normalize(userId);
        agentId = normalize(agentId);
        sessionId = normalize(sessionId);
        tenantId = tenantId == null ? "default" : tenantId;
        if (userId == null && agentId == null && sessionId == null) {
            throw new IllegalArgumentException("At least one of userId, agentId, or sessionId is required");
        }
    }

    public String stableKey() {
        String raw = String.join("|",
                tenantId,
                Objects.toString(userId, ""),
                Objects.toString(agentId, ""),
                Objects.toString(sessionId, ""));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 12);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
