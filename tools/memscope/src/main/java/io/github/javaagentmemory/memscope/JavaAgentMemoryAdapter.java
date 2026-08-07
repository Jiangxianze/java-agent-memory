package io.github.javaagentmemory.memscope;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;

public final class JavaAgentMemoryAdapter implements MemoryAdapter {

    private final HttpJsonClient http;

    public JavaAgentMemoryAdapter(String baseUrl) {
        this.http = new HttpJsonClient(baseUrl);
    }

    @Override
    public String name() {
        return "java-agent-memory";
    }

    @Override
    public String add(Scenario.Scope scope, Scenario.MemoryInput memory) throws Exception {
        Map<String, Object> body = Map.of(
                "scope", scope.asMap(),
                "content", memory.content(),
                "type", "SEMANTIC",
                "strategy", memory.memoryKey() == null ? "DIRECT" : "RECONCILE",
                "memoryKey", memory.memoryKey() == null ? memory.id() : memory.memoryKey());
        JsonNode response = http.send("POST", "/api/v1/memories", body,
                Map.of("Idempotency-Key", "memscope-" + memory.id()));
        JsonNode first = response.path("results").path(0);
        if (!first.hasNonNull("memoryId")) {
            throw new IllegalStateException("Java Agent Memory response contains no memoryId");
        }
        return first.path("memoryId").asText();
    }

    @Override
    public void delete(Scenario.Scope scope, String handle) throws Exception {
        http.send("DELETE", "/api/v1/memories/" + handle, null, Map.of());
    }

    @Override
    public List<String> search(Scenario.Scope scope, String query, int topK) throws Exception {
        JsonNode response = http.send("POST", "/api/v1/memories/search", Map.of(
                "scope", scope.asMap(),
                "query", query,
                "topK", topK), Map.of());
        List<String> results = new ArrayList<>();
        for (JsonNode match : response.path("results")) {
            JsonNode memory = match.path("memory");
            if (memory.hasNonNull("content")) {
                results.add(memory.path("content").asText());
            }
        }
        return List.copyOf(results);
    }
}
