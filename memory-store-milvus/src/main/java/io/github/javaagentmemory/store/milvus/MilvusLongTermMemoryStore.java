package io.github.javaagentmemory.store.milvus;

import io.github.javaagentmemory.core.model.MemoryCandidate;
import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.MemoryScope;
import io.github.javaagentmemory.core.model.MemorySource;
import io.github.javaagentmemory.core.model.MemoryType;
import io.github.javaagentmemory.core.model.Relation;
import io.github.javaagentmemory.core.port.LongTermMemoryStore;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MilvusLongTermMemoryStore implements LongTermMemoryStore {
    private static final String ID = "jam_id";
    private static final String SCOPE = "jam_scope";
    private static final String TENANT = "jam_tenant";
    private static final String USER = "jam_user";
    private static final String AGENT = "jam_agent";
    private static final String SESSION = "jam_session";
    private static final String TYPE = "jam_type";
    private static final String MEMORY_KEY = "jam_memory_key";
    private static final String METADATA = "jam_metadata";
    private static final String ENTITIES = "jam_entities";
    private static final String RELATIONS = "jam_relations";
    private static final String OCCURRED_AT = "jam_occurred_at";
    private static final String CREATED_AT = "jam_created_at";
    private static final String EXPIRES_AT = "jam_expires_at";
    private static final String SUPERSEDES_ID = "jam_supersedes_id";
    private static final String ACTIVE = "jam_active";

    private final VectorStore vectorStore;
    private final JsonMapper jsonMapper;

    public MilvusLongTermMemoryStore(VectorStore vectorStore, JsonMapper jsonMapper) {
        this.vectorStore = Objects.requireNonNull(vectorStore, "vectorStore is required");
        this.jsonMapper = Objects.requireNonNull(jsonMapper, "jsonMapper is required");
    }

    @Override
    public void save(MemoryRecord memory) {
        vectorStore.add(List.of(Document.builder()
                .id(memory.id().toString())
                .text(memory.content())
                .metadata(toMetadata(memory))
                .build()));
    }

    @Override
    public List<MemoryCandidate> search(
            MemoryScope scope,
            String query,
            Set<MemoryType> types,
            int limit
    ) {
        int fetchLimit = types.isEmpty() ? limit : Math.min(100, limit * 3);
        return searchDocuments(query, fetchLimit, scopeFilter(scope)).stream()
                .map(document -> fromDocument(document)
                        .map(memory -> new MemoryCandidate(
                                memory,
                                document.getScore() == null ? 0 : document.getScore(),
                                MemorySource.LONG_TERM)))
                .flatMap(Optional::stream)
                .filter(candidate -> types.isEmpty() || types.contains(candidate.memory().type()))
                .limit(limit)
                .toList();
    }

    @Override
    public Optional<MemoryRecord> findById(UUID memoryId) {
        return findDocumentById(memoryId, memoryId.toString()).flatMap(this::fromDocument);
    }

    @Override
    public List<MemoryRecord> findByIds(Collection<UUID> memoryIds) {
        return memoryIds.stream()
                .map(this::findById)
                .flatMap(Optional::stream)
                .toList();
    }

    @Override
    public Optional<MemoryRecord> findActiveByKey(MemoryScope scope, String memoryKey) {
        String filter = scopeFilter(scope)
                + " && " + MEMORY_KEY + " == '" + escape(memoryKey) + "'"
                + " && " + ACTIVE + " == true";
        return searchDocuments(memoryKey, 10, filter).stream()
                .map(this::fromDocument)
                .flatMap(Optional::stream)
                .max(Comparator.comparing(MemoryRecord::createdAt));
    }

    @Override
    public void delete(UUID memoryId) {
        vectorStore.delete(List.of(memoryId.toString()));
    }

    private List<Document> searchDocuments(String query, int topK, String filter) {
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(0.0)
                .filterExpression(filter)
                .build();
        return vectorStore.similaritySearch(request);
    }

    private Optional<Document> findDocumentById(UUID memoryId, String query) {
        return searchDocuments(
                query,
                1,
                ID + " == '" + escape(memoryId.toString()) + "'").stream().findFirst();
    }

    private Map<String, Object> toMetadata(MemoryRecord memory) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put(ID, memory.id().toString());
        metadata.put(SCOPE, memory.scope().stableKey());
        metadata.put(TENANT, memory.scope().tenantId());
        putNullable(metadata, USER, memory.scope().userId());
        putNullable(metadata, AGENT, memory.scope().agentId());
        putNullable(metadata, SESSION, memory.scope().sessionId());
        metadata.put(TYPE, memory.type().name());
        putNullable(metadata, MEMORY_KEY, memory.memoryKey());
        metadata.put(METADATA, jsonMapper.writeValueAsString(memory.metadata()));
        metadata.put(ENTITIES, jsonMapper.writeValueAsString(memory.entities()));
        metadata.put(RELATIONS, jsonMapper.writeValueAsString(memory.relations()));
        metadata.put(OCCURRED_AT, memory.occurredAt().toString());
        metadata.put(CREATED_AT, memory.createdAt().toString());
        putNullable(metadata, EXPIRES_AT, toString(memory.expiresAt()));
        putNullable(metadata, SUPERSEDES_ID, toString(memory.supersedesId()));
        metadata.put(ACTIVE, memory.active());
        return Map.copyOf(metadata);
    }

    private Optional<MemoryRecord> fromDocument(Document document) {
        try {
            Map<String, Object> metadata = document.getMetadata();
            UUID id = UUID.fromString(requiredString(metadata, ID));
            MemoryScope scope = new MemoryScope(
                    requiredString(metadata, TENANT),
                    nullableString(metadata, USER),
                    nullableString(metadata, AGENT),
                    nullableString(metadata, SESSION));
            MemoryRecord memory = new MemoryRecord(
                    id,
                    scope,
                    nullableString(metadata, MEMORY_KEY),
                    MemoryType.valueOf(requiredString(metadata, TYPE)),
                    Objects.requireNonNull(document.getText(), "Milvus document text is missing"),
                    readMap(nullableString(metadata, METADATA)),
                    readSet(nullableString(metadata, ENTITIES)),
                    readRelations(nullableString(metadata, RELATIONS)),
                    parseInstant(requiredString(metadata, OCCURRED_AT)),
                    parseInstant(requiredString(metadata, CREATED_AT)),
                    parseInstant(nullableString(metadata, EXPIRES_AT)),
                    parseUuid(nullableString(metadata, SUPERSEDES_ID)),
                    Boolean.parseBoolean(requiredString(metadata, ACTIVE)));
            return Optional.of(memory);
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }

    private Map<String, String> readMap(String json) {
        if (json == null) {
            return Map.of();
        }
        return jsonMapper.readValue(json, new TypeReference<Map<String, String>>() {
        });
    }

    private Set<String> readSet(String json) {
        if (json == null) {
            return Set.of();
        }
        return jsonMapper.readValue(json, new TypeReference<Set<String>>() {
        });
    }

    private List<Relation> readRelations(String json) {
        if (json == null) {
            return List.of();
        }
        return jsonMapper.readValue(json, new TypeReference<List<Relation>>() {
        });
    }

    private static String scopeFilter(MemoryScope scope) {
        return SCOPE + " == '" + escape(scope.stableKey()) + "'"
                + " && " + ACTIVE + " == true";
    }

    private static String requiredString(Map<String, Object> metadata, String key) {
        String value = nullableString(metadata, key);
        if (value == null) {
            throw new IllegalArgumentException("Missing metadata field: " + key);
        }
        return value;
    }

    private static String nullableString(Map<String, Object> metadata, String key) {
        Object value = metadata.get(key);
        return value == null ? null : String.valueOf(value);
    }

    private static void putNullable(Map<String, Object> metadata, String key, String value) {
        if (value != null) {
            metadata.put(key, value);
        }
    }

    private static String toString(Object value) {
        return value == null ? null : value.toString();
    }

    private static Instant parseInstant(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static UUID parseUuid(String value) {
        return value == null ? null : UUID.fromString(value);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("'", "\\'");
    }
}
