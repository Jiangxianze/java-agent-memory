package io.github.javaagentmemory.memscope;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Mem0AdapterTest {

    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/memories/add/", exchange -> respond(exchange,
                "{\"event_id\":\"evt-1\",\"status\":\"PENDING\"}"));
        server.createContext("/v1/event/evt-1/", exchange -> respond(exchange,
                "{\"status\":\"SUCCEEDED\",\"results\":[{\"memory_id\":\"mem-1\"}]}"));
        server.createContext("/v3/memories/search/", exchange -> respond(exchange,
                "{\"results\":[{\"id\":\"mem-1\",\"memory\":\"Alice prefers dark mode.\",\"score\":0.9}]}"));
        server.createContext("/v1/memories/mem-1/", exchange -> respond(exchange, ""));
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void mapsMem0V3AddEventSearchAndDelete() throws Exception {
        var adapter = new Mem0Adapter("http://127.0.0.1:" + server.getAddress().getPort(),
                "fixture-key", Duration.ofSeconds(2));
        var scope = new Scenario.Scope(null, "alice", "assistant", "run");

        String handle = adapter.add(scope, new Scenario.MemoryInput("theme", "dark mode", null));
        var results = adapter.search(scope, "theme", 5);
        adapter.delete(scope, handle);

        assertThat(handle).isEqualTo("mem-1");
        assertThat(results).containsExactly("Alice prefers dark mode.");
    }

    private void respond(HttpExchange exchange, String body) throws IOException {
        exchange.getRequestBody().readAllBytes();
        assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Token fixture-key");
        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int status = exchange.getRequestMethod().equals("DELETE") ? 204 : 200;
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        if (status != 204) exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
