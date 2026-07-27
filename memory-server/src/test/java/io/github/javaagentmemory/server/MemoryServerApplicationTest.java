package io.github.javaagentmemory.server;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MemoryServerApplicationTest {

    @Value("${local.server.port}")
    private int port;

    @Test
    void storesAndRetrievesAnExplainableMemory() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> addResponse = client.send(
                    post("/api/v1/memories", """
                            {
                              "scope": {"userId": "demo-user"},
                              "content": "The user prefers dark mode.",
                              "type": "SEMANTIC",
                              "strategy": "RECONCILE",
                              "memoryKey": "preference.theme"
                            }
                            """),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(addResponse.statusCode()).isEqualTo(201);
            assertThat(addResponse.body()).contains("\"status\":\"ADDED\"");

            HttpResponse<String> searchResponse = client.send(
                    post("/api/v1/memories/search", """
                            {
                              "scope": {"userId": "demo-user"},
                              "query": "Which interface theme does the user like?",
                              "topK": 3
                            }
                            """),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(searchResponse.statusCode()).isEqualTo(200);
            assertThat(searchResponse.body())
                    .contains("The user prefers dark mode.")
                    .contains("\"finalScore\":");

            HttpResponse<String> healthResponse = client.send(
                    get("/actuator/health"),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(healthResponse.statusCode()).isEqualTo(200);
            assertThat(healthResponse.body()).contains("\"status\":\"UP\"");

            HttpResponse<String> openApiResponse = client.send(
                    get("/v3/api-docs"),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(openApiResponse.statusCode()).isEqualTo(200);
            assertThat(openApiResponse.body())
                    .contains("\"title\":\"Java Agent Memory API\"")
                    .contains("/api/v1/memories/search");
        }
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", "test-request")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private HttpRequest get(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET()
                .build();
    }
}
