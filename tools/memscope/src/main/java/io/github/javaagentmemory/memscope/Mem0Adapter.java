package io.github.javaagentmemory.memscope;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;

public final class Mem0Adapter implements MemoryAdapter {

    private final HttpJsonClient http;
    private final Map<String, String> headers;
    private final Duration waitTimeout;

    public Mem0Adapter(String baseUrl, String apiKey, Duration waitTimeout) {
        this.http = new HttpJsonClient(baseUrl);
        this.headers = Map.of("Authorization", "Token " + apiKey);
        this.waitTimeout = waitTimeout;
    }

    @Override
    public String name() {
        return "mem0-v3";
    }

    @Override
    public String add(Scenario.Scope scope, Scenario.MemoryInput memory) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messages", List.of(Map.of("role", "user", "content", memory.content())));
        putScope(body, scope);
        body.put("metadata", Map.of("memscope_id", memory.id()));
        body.put("infer", false);
        JsonNode response = http.send("POST", "/v3/memories/add/", body, headers);
        if (response.hasNonNull("id")) {
            return response.path("id").asText();
        }
        String eventId = response.path("event_id").asText(null);
        if (eventId == null) {
            throw new IllegalStateException("Mem0 add response contains neither id nor event_id");
        }
        return waitForMemoryId(eventId);
    }

    @Override
    public void delete(Scenario.Scope scope, String handle) throws Exception {
        http.send("DELETE", "/v1/memories/" + handle + "/", null, headers);
    }

    @Override
    public List<String> search(Scenario.Scope scope, String query, int topK) throws Exception {
        Map<String, Object> filters = new LinkedHashMap<>();
        if (scope.userId() != null) filters.put("user_id", scope.userId());
        if (scope.agentId() != null) filters.put("agent_id", scope.agentId());
        if (scope.sessionId() != null) filters.put("run_id", scope.sessionId());
        JsonNode response = http.send("POST", "/v3/memories/search/", Map.of(
                "query", query,
                "filters", filters,
                "top_k", topK,
                "threshold", 0.0), headers);
        List<String> results = new ArrayList<>();
        for (JsonNode item : response.path("results")) {
            if (item.hasNonNull("memory")) {
                results.add(item.path("memory").asText());
            }
        }
        return List.copyOf(results);
    }

    private String waitForMemoryId(String eventId) throws Exception {
        Instant deadline = Instant.now().plus(waitTimeout);
        while (Instant.now().isBefore(deadline)) {
            JsonNode event = http.send("GET", "/v1/event/" + eventId + "/", null, headers);
            String status = event.path("status").asText("");
            if (status.equalsIgnoreCase("FAILED")) {
                throw new IllegalStateException("Mem0 add event failed");
            }
            String id = findMemoryId(event);
            if (id != null) {
                return id;
            }
            Thread.sleep(500);
        }
        throw new IllegalStateException("Mem0 add event did not complete within " + waitTimeout);
    }

    private String findMemoryId(JsonNode node) {
        if (node.isObject()) {
            if (node.hasNonNull("memory_id")) return node.path("memory_id").asText();
            if (node.hasNonNull("id") && !node.has("event_id")) return node.path("id").asText();
            var fields = node.properties().iterator();
            while (fields.hasNext()) {
                String value = findMemoryId(fields.next().getValue());
                if (value != null) return value;
            }
        }
        else if (node.isArray()) {
            for (JsonNode item : node) {
                String value = findMemoryId(item);
                if (value != null) return value;
            }
        }
        return null;
    }

    private void putScope(Map<String, Object> body, Scenario.Scope scope) {
        if (scope.userId() != null) body.put("user_id", scope.userId());
        if (scope.agentId() != null) body.put("agent_id", scope.agentId());
        if (scope.sessionId() != null) body.put("run_id", scope.sessionId());
    }
}
