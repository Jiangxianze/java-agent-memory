package io.github.javaagentmemory.server.api;

import io.github.javaagentmemory.core.AgentMemory;
import io.github.javaagentmemory.core.model.AddMemoryResult;
import io.github.javaagentmemory.core.model.MemoryEvent;
import io.github.javaagentmemory.core.model.MemoryMatch;
import io.github.javaagentmemory.core.model.MemoryRecord;
import io.github.javaagentmemory.core.model.SearchMemoryResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class MemoryController {
    private final AgentMemory agentMemory;

    public MemoryController(AgentMemory agentMemory) {
        this.agentMemory = agentMemory;
    }

    @PostMapping("/memories")
    ResponseEntity<AddMemoryResult> add(
            @Valid @RequestBody MemoryApiModels.AddMemoryRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        if (idempotencyKey != null && idempotencyKey.length() > 256) {
            throw new IllegalArgumentException("Idempotency-Key must not exceed 256 characters");
        }
        AddMemoryResult result = agentMemory.add(request.toCommand(idempotencyKey));
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/memories/search")
    SearchMemoryResult search(
            @Valid @RequestBody MemoryApiModels.SearchMemoryRequest request
    ) {
        return agentMemory.search(request.toQuery());
    }

    @PostMapping("/context")
    MemoryApiModels.MemoryContextResponse context(
            @Valid @RequestBody MemoryApiModels.SearchMemoryRequest request
    ) {
        SearchMemoryResult result = agentMemory.search(request.toQuery());
        StringBuilder context = new StringBuilder("<memory-context>\n");
        for (MemoryMatch match : result.results()) {
            context.append("- [")
                    .append(match.memory().type())
                    .append(" score=")
                    .append(String.format(Locale.ROOT, "%.4f", match.score().finalScore()))
                    .append("] ")
                    .append(escapeContext(match.memory().content()))
                    .append('\n');
        }
        context.append("</memory-context>");
        return new MemoryApiModels.MemoryContextResponse(context.toString(), result.results().size());
    }

    @GetMapping("/memories/{memoryId}")
    MemoryRecord get(@PathVariable UUID memoryId) {
        return agentMemory.get(memoryId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Memory not found"));
    }

    @GetMapping("/memories/{memoryId}/history")
    List<MemoryEvent> history(@PathVariable UUID memoryId) {
        if (agentMemory.get(memoryId).isEmpty() && agentMemory.history(memoryId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Memory not found");
        }
        return agentMemory.history(memoryId);
    }

    @DeleteMapping("/memories/{memoryId}")
    ResponseEntity<Void> delete(@PathVariable UUID memoryId) {
        if (!agentMemory.delete(memoryId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Memory not found");
        }
        return ResponseEntity.noContent().build();
    }

    private static String escapeContext(String content) {
        return content
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
