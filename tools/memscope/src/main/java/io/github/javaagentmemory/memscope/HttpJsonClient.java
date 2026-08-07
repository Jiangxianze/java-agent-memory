package io.github.javaagentmemory.memscope;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

final class HttpJsonClient {

    private final URI baseUri;
    private final HttpClient client;
    private final ObjectMapper mapper;

    HttpJsonClient(String baseUrl) {
        this.baseUri = URI.create(baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl);
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.mapper = new ObjectMapper();
    }

    ObjectMapper mapper() {
        return mapper;
    }

    JsonNode send(String method, String path, Object body, Map<String, String> headers) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve(path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");
        headers.forEach(request::header);
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        }
        else {
            request.header("Content-Type", "application/json");
            request.method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        }
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("HTTP " + response.statusCode() + " from " + path + ": " + limited(response.body()));
        }
        if (response.body() == null || response.body().isBlank()) {
            return mapper.nullNode();
        }
        return mapper.readTree(response.body());
    }

    private String limited(String body) {
        String normalized = body.replaceAll("(?i)(token|password|secret|api[_-]?key)(\\s*[=:]\\s*)[^\\s,]+", "$1$2[REDACTED]");
        return normalized.length() <= 300 ? normalized : normalized.substring(0, 300) + "…";
    }
}
