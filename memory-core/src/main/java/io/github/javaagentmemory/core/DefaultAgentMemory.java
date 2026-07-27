package io.github.javaagentmemory.core;

import io.github.javaagentmemory.core.model.AddMemoryCommand;
import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.ExtractedMemory;
import io.github.javaagentmemory.core.model.MemoryCandidate;
import io.github.javaagentmemory.core.model.MemoryEvent;
import io.github.javaagentmemory.core.model.MemoryEventType;
import io.github.javaagentmemory.core.model.MemoryMatch;
import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemorySource;
import io.github.javaagentmemory.core.model.MemoryType;
import io.github.javaagentmemory.core.model.MemoryWriteResult;
import io.github.javaagentmemory.core.model.MemoryWriteStatus;
import io.github.javaagentmemory.core.model.ScoreBreakdown;
import io.github.javaagentmemory.core.model.SearchMemoryQuery;
import io.github.javaagentmemory.core.model.SearchMemoryResult;
import io.github.javaagentmemory.core.model.WriteStrategy;
import io.github.javaagentmemory.core.port.EmbeddingProvider;
import io.github.javaagentmemory.core.port.EntityGraphStore;
import io.github.javaagentmemory.core.port.IdempotencyStore;
import io.github.javaagentmemory.core.port.LongTermMemoryStore;
import io.github.javaagentmemory.core.port.MemoryEventStore;
import io.github.javaagentmemory.core.port.MemoryExtractor;
import io.github.javaagentmemory.core.port.WorkingMemoryStore;
import io.github.javaagentmemory.core.util.TextSignals;
import io.github.javaagentmemory.core.util.VectorMath;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class DefaultAgentMemory implements AgentMemory {
    private final WorkingMemoryStore workingMemoryStore;
    private final LongTermMemoryStore longTermMemoryStore;
    private final MemoryEventStore eventStore;
    private final EntityGraphStore entityGraphStore;
    private final IdempotencyStore idempotencyStore;
    private final MemoryExtractor extractor;
    private final EmbeddingProvider embeddingProvider;
    private final MemoryEngineOptions options;

    public DefaultAgentMemory(
            WorkingMemoryStore workingMemoryStore,
            LongTermMemoryStore longTermMemoryStore,
            MemoryEventStore eventStore,
            EntityGraphStore entityGraphStore,
            IdempotencyStore idempotencyStore,
            MemoryExtractor extractor,
            EmbeddingProvider embeddingProvider,
            MemoryEngineOptions options
    ) {
        this.workingMemoryStore = Objects.requireNonNull(workingMemoryStore);
        this.longTermMemoryStore = Objects.requireNonNull(longTermMemoryStore);
        this.eventStore = Objects.requireNonNull(eventStore);
        this.entityGraphStore = Objects.requireNonNull(entityGraphStore);
        this.idempotencyStore = Objects.requireNonNull(idempotencyStore);
        this.extractor = Objects.requireNonNull(extractor);
        this.embeddingProvider = Objects.requireNonNull(embeddingProvider);
        this.options = Objects.requireNonNull(options);
    }

    @Override
    public AddMemoryResult add(AddMemoryCommand command) {
        if (command.idempotencyKey() != null) {
            Optional<AddMemoryResult> existing = idempotencyStore.get(
                    command.scope(),
                    command.idempotencyKey());
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        List<ExtractedMemory> extractedMemories = extractor.extract(command);
        List<MemoryWriteResult> writeResults = new ArrayList<>();
        for (ExtractedMemory extracted : extractedMemories) {
            writeResults.add(write(command, extracted));
        }

        AddMemoryResult result = new AddMemoryResult(UUID.randomUUID(), writeResults, Instant.now());
        if (command.idempotencyKey() != null) {
            idempotencyStore.put(
                    command.scope(),
                    command.idempotencyKey(),
                    result,
                    options.idempotencyTtl());
        }
        return result;
    }

    @Override
    public SearchMemoryResult search(SearchMemoryQuery query) {
        int candidateLimit = Math.max(query.topK(), query.topK() * options.candidateMultiplier());
        Map<UUID, MemoryCandidate> candidates = new LinkedHashMap<>();

        longTermMemoryStore.search(query.scope(), query.query(), query.types(), candidateLimit)
                .forEach(candidate -> mergeCandidate(candidates, candidate));

        Set<String> queryEntities = TextSignals.entities(query.query());
        Set<UUID> graphMemoryIds = entityGraphStore.relatedMemoryIds(
                query.scope(),
                queryEntities,
                options.graphCandidateLimit());
        longTermMemoryStore.findByIds(graphMemoryIds).stream()
                .filter(memory -> query.types().isEmpty() || query.types().contains(memory.type()))
                .map(memory -> new MemoryCandidate(memory, 0.20, MemorySource.GRAPH))
                .forEach(candidate -> mergeCandidate(candidates, candidate));

        if (query.includeWorking()
                && (query.types().isEmpty() || query.types().contains(MemoryType.WORKING))) {
            float[] queryEmbedding = embeddingProvider.embed(query.query());
            workingMemoryStore.recent(query.scope(), candidateLimit, query.asOf()).stream()
                    .map(memory -> new MemoryCandidate(
                            memory,
                            VectorMath.cosine(queryEmbedding, embeddingProvider.embed(memory.content())),
                            MemorySource.WORKING))
                    .forEach(candidate -> mergeCandidate(candidates, candidate));
        }

        Set<String> queryTokens = TextSignals.tokens(query.query());
        List<MemoryMatch> matches = candidates.values().stream()
                .filter(candidate -> candidate.memory().active())
                .filter(candidate -> !candidate.memory().isExpired(query.asOf()))
                .map(candidate -> score(candidate, queryTokens, queryEntities, query.asOf()))
                .sorted(Comparator.comparingDouble(
                        (MemoryMatch match) -> match.score().finalScore()).reversed())
                .limit(query.topK())
                .toList();

        return new SearchMemoryResult(UUID.randomUUID(), matches, Instant.now());
    }

    @Override
    public Optional<MemoryRecord> get(UUID memoryId) {
        Optional<MemoryRecord> working = workingMemoryStore.findById(memoryId);
        return working.isPresent() ? working : longTermMemoryStore.findById(memoryId);
    }

    @Override
    public List<MemoryEvent> history(UUID memoryId) {
        return eventStore.history(memoryId);
    }

    @Override
    public boolean delete(UUID memoryId) {
        Optional<MemoryRecord> existing = get(memoryId);
        if (existing.isEmpty()) {
            return false;
        }
        MemoryRecord memory = existing.get();
        if (memory.type() == MemoryType.WORKING) {
            workingMemoryStore.delete(memoryId);
        } else {
            longTermMemoryStore.delete(memoryId);
        }
        entityGraphStore.unlink(memoryId);
        appendEvent(MemoryEventType.DELETED, memoryId, memory, Map.of());
        return true;
    }

    private MemoryWriteResult write(AddMemoryCommand command, ExtractedMemory extracted) {
        Optional<MemoryRecord> duplicate = findExactDuplicate(command, extracted);
        if (duplicate.isPresent()) {
            MemoryRecord existing = duplicate.get();
            appendEvent(
                    MemoryEventType.DUPLICATE_SKIPPED,
                    existing.id(),
                    existing,
                    Map.of("strategy", command.strategy().name()));
            return new MemoryWriteResult(
                    existing.id(),
                    MemoryWriteStatus.SKIPPED_DUPLICATE,
                    null,
                    existing.content());
        }

        MemoryRecord supersededMemory = null;
        if (command.strategy() == WriteStrategy.RECONCILE
                && extracted.type() != MemoryType.WORKING
                && extracted.memoryKey() != null) {
            supersededMemory = longTermMemoryStore.findActiveByKey(
                    command.scope(),
                    extracted.memoryKey()).orElse(null);
        }
        UUID supersededId = supersededMemory == null ? null : supersededMemory.id();

        Instant now = Instant.now();
        Instant expiresAt = extracted.type() == MemoryType.WORKING
                ? now.plus(command.workingTtl())
                : null;
        MemoryRecord memory = new MemoryRecord(
                UUID.randomUUID(),
                command.scope(),
                extracted.memoryKey(),
                extracted.type(),
                extracted.content(),
                mergeMetadata(command.metadata(), extracted.metadata()),
                extracted.entities(),
                extracted.relations(),
                extracted.occurredAt(),
                now,
                expiresAt,
                supersededId,
                true);

        if (memory.type() == MemoryType.WORKING) {
            workingMemoryStore.save(memory);
        } else {
            longTermMemoryStore.save(memory);
        }
        entityGraphStore.link(memory);
        if (supersededMemory != null) {
            longTermMemoryStore.delete(supersededMemory.id());
            entityGraphStore.unlink(supersededMemory.id());
            appendEvent(
                    MemoryEventType.SUPERSEDED,
                    supersededMemory.id(),
                    supersededMemory,
                    Map.of("replacementId", memory.id().toString()));
        }
        appendEvent(
                MemoryEventType.ADDED,
                memory.id(),
                memory,
                supersededId == null ? Map.of() : Map.of("supersedesId", supersededId.toString()));

        return new MemoryWriteResult(
                memory.id(),
                supersededId == null ? MemoryWriteStatus.ADDED : MemoryWriteStatus.SUPERSEDED,
                supersededId,
                memory.content());
    }

    private Optional<MemoryRecord> findExactDuplicate(
            AddMemoryCommand command,
            ExtractedMemory extracted
    ) {
        String normalizedContent = TextSignals.normalize(extracted.content());
        if (extracted.type() == MemoryType.WORKING) {
            return workingMemoryStore.recent(command.scope(), 100, Instant.now()).stream()
                    .filter(memory -> TextSignals.normalize(memory.content()).equals(normalizedContent))
                    .findFirst();
        }

        if (extracted.memoryKey() != null) {
            Optional<MemoryRecord> byKey = longTermMemoryStore.findActiveByKey(
                    command.scope(),
                    extracted.memoryKey());
            if (byKey.isPresent()
                    && TextSignals.normalize(byKey.get().content()).equals(normalizedContent)) {
                return byKey;
            }
        }

        return longTermMemoryStore.search(
                        command.scope(),
                        extracted.content(),
                        Set.of(extracted.type()),
                        8).stream()
                .map(MemoryCandidate::memory)
                .filter(memory -> TextSignals.normalize(memory.content()).equals(normalizedContent))
                .findFirst();
    }

    private MemoryMatch score(
            MemoryCandidate candidate,
            Set<String> queryTokens,
            Set<String> queryEntities,
            Instant asOf
    ) {
        MemoryRecord memory = candidate.memory();
        Set<String> memoryTokens = TextSignals.tokens(memory.content());
        double keywordScore = TextSignals.jaccard(queryTokens, memoryTokens);
        Set<String> matchedEntities = TextSignals.intersection(queryEntities, memory.entities());
        double entityScore = queryEntities.isEmpty()
                ? 0
                : (double) matchedEntities.size() / queryEntities.size();
        double recencyScore = recency(memory.occurredAt(), asOf, options.recencyHalfLife());
        double workingBoost = candidate.source() == MemorySource.WORKING
                ? options.workingMemoryBoost()
                : 0;
        double finalScore = clamp(
                candidate.semanticScore() * options.semanticWeight()
                        + keywordScore * options.keywordWeight()
                        + entityScore * options.entityWeight()
                        + recencyScore * options.recencyWeight()
                        + workingBoost);
        ScoreBreakdown breakdown = new ScoreBreakdown(
                round(candidate.semanticScore()),
                round(keywordScore),
                round(entityScore),
                round(recencyScore),
                round(workingBoost),
                round(finalScore),
                matchedEntities);
        return new MemoryMatch(memory, candidate.source(), breakdown);
    }

    private void appendEvent(
            MemoryEventType type,
            UUID memoryId,
            MemoryRecord memory,
            Map<String, String> details
    ) {
        eventStore.append(new MemoryEvent(
                UUID.randomUUID(),
                type,
                memoryId,
                memory.scope(),
                details,
                Instant.now()));
    }

    private static void mergeCandidate(
            Map<UUID, MemoryCandidate> candidates,
            MemoryCandidate incoming
    ) {
        candidates.merge(
                incoming.memory().id(),
                incoming,
                (existing, replacement) -> {
                    double semanticScore = Math.max(
                            existing.semanticScore(),
                            replacement.semanticScore());
                    MemorySource source = sourcePriority(existing.source()) >= sourcePriority(replacement.source())
                            ? existing.source()
                            : replacement.source();
                    return new MemoryCandidate(existing.memory(), semanticScore, source);
                });
    }

    private static int sourcePriority(MemorySource source) {
        return switch (source) {
            case WORKING -> 3;
            case LONG_TERM -> 2;
            case GRAPH -> 1;
        };
    }

    private static double recency(Instant occurredAt, Instant asOf, Duration halfLife) {
        if (occurredAt.isAfter(asOf)) {
            return 1.0;
        }
        double ageMillis = Duration.between(occurredAt, asOf).toMillis();
        return Math.pow(0.5, ageMillis / halfLife.toMillis());
    }

    private static Map<String, String> mergeMetadata(
            Map<String, String> commandMetadata,
            Map<String, String> extractedMetadata
    ) {
        Map<String, String> merged = new HashMap<>(commandMetadata);
        merged.putAll(extractedMetadata);
        return Map.copyOf(merged);
    }

    private static double round(double value) {
        return Math.round(value * 10_000.0) / 10_000.0;
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
