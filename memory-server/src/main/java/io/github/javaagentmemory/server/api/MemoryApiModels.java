package io.github.javaagentmemory.server.api;

import io.github.javaagentmemory.core.model.AddMemoryCommand;
import io.github.javaagentmemory.core.model.ConversationMessage;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.model.MemoryType;
import io.github.javaagentmemory.core.model.MessageRole;
import io.github.javaagentmemory.core.model.SearchMemoryQuery;
import io.github.javaagentmemory.core.model.WriteStrategy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MemoryApiModels {
    private MemoryApiModels() {
    }

    public record ScopeRequest(
            @Size(max = 256) String tenantId,
            @Size(max = 256) String userId,
            @Size(max = 256) String agentId,
            @Size(max = 256) String sessionId
    ) {
        MemoryScope toDomain() {
            return new MemoryScope(tenantId, userId, agentId, sessionId);
        }
    }

    public record MessageRequest(
            @NotNull MessageRole role,
            @NotBlank @Size(max = 32_768) String content,
            Instant createdAt
    ) {
        ConversationMessage toDomain() {
            return new ConversationMessage(role, content, createdAt);
        }
    }

    public record AddMemoryRequest(
            @NotNull @Valid ScopeRequest scope,
            @Size(max = 32_768) String content,
            @Size(max = 100) List<@Valid MessageRequest> messages,
            MemoryType type,
            WriteStrategy strategy,
            @Size(max = 256) String memoryKey,
            @Size(max = 100) Map<String, String> metadata,
            @Min(1) @Max(2_592_000) Long workingTtlSeconds
    ) {
        AddMemoryCommand toCommand(String idempotencyKey) {
            List<ConversationMessage> domainMessages = messages == null
                    ? List.of()
                    : messages.stream().map(MessageRequest::toDomain).toList();
            return new AddMemoryCommand(
                    scope.toDomain(),
                    content,
                    domainMessages,
                    type,
                    strategy,
                    memoryKey,
                    metadata,
                    workingTtlSeconds == null
                            ? Duration.ofHours(2)
                            : Duration.ofSeconds(workingTtlSeconds),
                    idempotencyKey);
        }
    }

    public record SearchMemoryRequest(
            @NotNull @Valid ScopeRequest scope,
            @NotBlank @Size(max = 4_096) String query,
            @Min(1) @Max(100) Integer topK,
            Set<MemoryType> types,
            Instant asOf,
            Boolean includeWorking
    ) {
        SearchMemoryQuery toQuery() {
            return new SearchMemoryQuery(
                    scope.toDomain(),
                    query,
                    topK == null ? 5 : topK,
                    types,
                    asOf,
                    includeWorking == null || includeWorking);
        }
    }

    public record MemoryContextResponse(
            String context,
            int count
    ) {
    }
}
