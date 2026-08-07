package io.github.javaagentmemory.memscope;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JavaAgentMemoryAdapterTest {

    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/memories/search", exchange -> respond(exchange,
                "{\"results\":[{\"memory\":{\"content\":\"Alice prefers dark mode.\"}}]}"));
        server.createContext("/api/v1/memories", exchange -> {
            if (exchange.getRequestMethod().equals("DELETE")) respond(exchange, "");
            else respond(exchange, "{\"results\":[{\"memoryId\":\"00000000-0000-0000-0000-000000000001\"}]}");
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void mapsJavaAgentMemoryRestContract() throws Exception {
        var adapter = new JavaAgentMemoryAdapter("http://127.0.0.1:" + server.getAddress().getPort());
        var scope = new Scenario.Scope("fixture", "alice", "assistant", "run");
        String handle = adapter.add(scope, new Scenario.MemoryInput("theme", "dark mode", "preference.theme"));
        List<String> results = adapter.search(scope, "theme", 5);
        adapter.delete(scope, handle);

        assertThat(handle).isEqualTo("00000000-0000-0000-0000-000000000001");
        assertThat(results).containsExactly("Alice prefers dark mode.");
    }

    private void respond(HttpExchange exchange, String body) throws IOException {
        exchange.getRequestBody().readAllBytes();
        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int status = exchange.getRequestMethod().equals("DELETE") ? 204 : 200;
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, status == 204 ? -1 : bytes.length);
        if (status != 204) exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
