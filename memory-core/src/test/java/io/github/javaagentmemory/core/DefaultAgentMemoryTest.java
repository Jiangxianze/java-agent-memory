package io.github.javaagentmemory.core;

import io.github.javaagentmemory.core.embedded.HashingEmbeddingProvider;
import io.github.javaagentmemory.core.embedded.HeuristicMemoryExtractor;
import io.github.javaagentmemory.core.embedded.InMemoryEntityGraphStore;
import io.github.javaagentmemory.core.embedded.InMemoryIdempotencyStore;
import io.github.javaagentmemory.core.embedded.InMemoryLongTermMemoryStore;
import io.github.javaagentmemory.core.embedded.InMemoryMemoryEventStore;
import io.github.javaagentmemory.core.embedded.InMemoryWorkingMemoryStore;
import io.github.javaagentmemory.core.model.AddMemoryCommand;
import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.MemoryEventType;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.model.MemoryType;
import io.github.javaagentmemory.core.model.MemoryWriteStatus;
import io.github.javaagentmemory.core.model.SearchMemoryQuery;
import io.github.javaagentmemory.core.model.WriteStrategy;
import io.github.javaagentmemory.core.port.EmbeddingProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultAgentMemoryTest {
    private static final MemoryScope SCOPE = new MemoryScope(
            "demo",
            "alice",
            "assistant",
            "session-1");

    private AgentMemory memory;

    @BeforeEach
    void setUp() {
        EmbeddingProvider embedding = new HashingEmbeddingProvider();
        memory = new DefaultAgentMemory(
                new InMemoryWorkingMemoryStore(),
                new InMemoryLongTermMemoryStore(embedding),
                new InMemoryMemoryEventStore(),
                new InMemoryEntityGraphStore(),
                new InMemoryIdempotencyStore(),
                new HeuristicMemoryExtractor(),
                embedding,
                MemoryEngineOptions.defaults());
    }

    @Test
    void addsAndExplainsMemorySearch() {
        AddMemoryResult added = memory.add(command(
                "Alice prefers dark mode",
                MemoryType.SEMANTIC,
                WriteStrategy.DIRECT,
                "preference.theme",
                "request-1"));

        var result = memory.search(new SearchMemoryQuery(
                SCOPE,
                "What theme does Alice prefer?",
                5,
                Set.of(MemoryType.SEMANTIC),
                Instant.now(),
                true));

        assertThat(added.results()).hasSize(1);
        assertThat(result.results()).hasSize(1);
        assertThat(result.results().getFirst().memory().content())
                .isEqualTo("Alice prefers dark mode");
        assertThat(result.results().getFirst().score().finalScore()).isPositive();
        assertThat(result.results().getFirst().score().semantic()).isBetween(0.0, 1.0);
    }

    @Test
    void returnsTheSameResultForAnIdempotencyKey() {
        AddMemoryCommand command = command(
                "Alice likes espresso",
                MemoryType.SEMANTIC,
                WriteStrategy.DIRECT,
                "preference.coffee",
                "same-request");

        AddMemoryResult first = memory.add(command);
        AddMemoryResult second = memory.add(command);

        assertThat(second).isEqualTo(first);
        assertThat(memory.search(new SearchMemoryQuery(
                SCOPE,
                "espresso",
                10,
                Set.of(),
                Instant.now(),
                true)).results()).hasSize(1);
    }

    @Test
    void reconcilesAStableMemoryKeyAndKeepsAuditHistory() {
        AddMemoryResult original = memory.add(command(
                "Alice prefers dark mode",
                MemoryType.SEMANTIC,
                WriteStrategy.RECONCILE,
                "preference.theme",
                "request-old"));
        AddMemoryResult replacement = memory.add(command(
                "Alice prefers light mode",
                MemoryType.SEMANTIC,
                WriteStrategy.RECONCILE,
                "preference.theme",
                "request-new"));

        var originalId = original.results().getFirst().memoryId();
        assertThat(memory.get(originalId)).isEmpty();
        assertThat(memory.history(originalId))
                .extracting(event -> event.type())
                .containsExactly(MemoryEventType.ADDED, MemoryEventType.SUPERSEDED);
        assertThat(replacement.results().getFirst().status())
                .isEqualTo(MemoryWriteStatus.SUPERSEDED);
        assertThat(replacement.results().getFirst().supersededMemoryId())
                .isEqualTo(originalId);
    }

    @Test
    void givesWorkingMemoryAnExplicitBoost() {
        memory.add(command(
                "The current task is preparing a release",
                MemoryType.WORKING,
                WriteStrategy.DIRECT,
                null,
                "working-request"));

        var result = memory.search(new SearchMemoryQuery(
                SCOPE,
                "current release task",
                5,
                Set.of(),
                Instant.now(),
                true));

        assertThat(result.results()).hasSize(1);
        assertThat(result.results().getFirst().score().workingMemoryBoost()).isPositive();
    }

    @Test
    void workingMemoryDoesNotSupersedeDurableMemoryWithTheSameKey() {
        AddMemoryResult durable = memory.add(command(
                "Alice prefers dark mode",
                MemoryType.SEMANTIC,
                WriteStrategy.RECONCILE,
                "preference.theme",
                "durable-request"));

        memory.add(command(
                "Use light mode for the current screenshot",
                MemoryType.WORKING,
                WriteStrategy.RECONCILE,
                "preference.theme",
                "working-request"));

        assertThat(memory.get(durable.results().getFirst().memoryId())).isPresent();
        assertThat(memory.history(durable.results().getFirst().memoryId()))
                .extracting(event -> event.type())
                .containsExactly(MemoryEventType.ADDED);
    }

    private static AddMemoryCommand command(
            String content,
            MemoryType type,
            WriteStrategy strategy,
            String memoryKey,
            String idempotencyKey
    ) {
        return new AddMemoryCommand(
                SCOPE,
                content,
                List.of(),
                type,
                strategy,
                memoryKey,
                Map.of("source", "test"),
                Duration.ofHours(2),
                idempotencyKey);
    }
}
