package io.github.javaagentmemory.memscope;

import java.util.List;
import java.util.Map;

public record Scenario(String name, Scope scope, List<Phase> phases) {

    public Scenario {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("scenario name is required");
        }
        scope = scope == null ? new Scope(null, "memscope", "memscope", "memscope") : scope;
        phases = phases == null ? List.of() : List.copyOf(phases);
        if (phases.isEmpty()) {
            throw new IllegalArgumentException("scenario must contain at least one phase");
        }
    }

    public record Scope(String tenantId, String userId, String agentId, String sessionId) {
        public Map<String, String> asMap() {
            var values = new java.util.LinkedHashMap<String, String>();
            if (tenantId != null) values.put("tenantId", tenantId);
            if (userId != null) values.put("userId", userId);
            if (agentId != null) values.put("agentId", agentId);
            if (sessionId != null) values.put("sessionId", sessionId);
            return Map.copyOf(values);
        }
    }

    public record Phase(String name, List<MemoryInput> add, List<String> delete, List<QueryCase> queries) {
        public Phase {
            name = name == null ? "phase" : name;
            add = add == null ? List.of() : List.copyOf(add);
            delete = delete == null ? List.of() : List.copyOf(delete);
            queries = queries == null ? List.of() : List.copyOf(queries);
        }
    }

    public record MemoryInput(String id, String content, String memoryKey) {
        public MemoryInput {
            if (id == null || id.isBlank() || content == null || content.isBlank()) {
                throw new IllegalArgumentException("memory id and content are required");
            }
        }
    }

    public record QueryCase(
            String id,
            String query,
            Integer topK,
            List<String> expected,
            List<String> forbidden,
            List<String> mustForget) {
        public QueryCase {
            if (id == null || id.isBlank() || query == null || query.isBlank()) {
                throw new IllegalArgumentException("query id and query are required");
            }
            expected = expected == null ? List.of() : List.copyOf(expected);
            forbidden = forbidden == null ? List.of() : List.copyOf(forbidden);
            mustForget = mustForget == null ? List.of() : List.copyOf(mustForget);
        }

        public int effectiveTopK() {
            return topK == null ? 5 : topK;
        }
    }
}
