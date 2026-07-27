package io.github.javaagentmemory.core.embedded;

import io.github.javaagentmemory.core.model.AddMemoryCommand;
import io.github.javaagentmemory.core.model.ConversationMessage;
import io.github.javaagentmemory.core.model.ExtractedMemory;
import io.github.javaagentmemory.core.model.MemoryType;
import io.github.javaagentmemory.core.model.MessageRole;
import io.github.javaagentmemory.core.port.MemoryExtractor;
import io.github.javaagentmemory.core.util.TextSignals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class HeuristicMemoryExtractor implements MemoryExtractor {
    private static final Pattern PROCEDURAL = Pattern.compile(
            "(?i).*(always|usually|workflow|process|habit|每次|通常|习惯|流程|总是).*");
    private static final Pattern EPISODIC = Pattern.compile(
            "(?i).*(today|yesterday|tomorrow|last\\s+(week|month|year)|今天|昨天|明天|上周|上个月|去年|\\d{4}[-/年]).*");

    @Override
    public List<ExtractedMemory> extract(AddMemoryCommand command) {
        if (command.content() != null) {
            return List.of(toMemory(
                    command.content(),
                    command.type(),
                    command.memoryKey(),
                    command.metadata(),
                    null));
        }

        List<ConversationMessage> candidates = command.messages().stream()
                .filter(message -> message.role() == MessageRole.USER || message.role() == MessageRole.ASSISTANT)
                .filter(message -> !looksLikePureQuestion(message.content()))
                .toList();

        List<ExtractedMemory> extracted = new ArrayList<>();
        for (int index = 0; index < candidates.size(); index++) {
            ConversationMessage message = candidates.get(index);
            Map<String, String> metadata = new HashMap<>(command.metadata());
            metadata.put("sourceRole", message.role().name());
            String memoryKey = command.memoryKey();
            if (memoryKey != null && candidates.size() > 1) {
                memoryKey = memoryKey + ":" + index;
            }
            extracted.add(toMemory(
                    message.content(),
                    inferType(message.content(), command.type()),
                    memoryKey,
                    metadata,
                    message.createdAt()));
        }
        return List.copyOf(extracted);
    }

    private static ExtractedMemory toMemory(
            String content,
            MemoryType type,
            String memoryKey,
            Map<String, String> metadata,
            java.time.Instant occurredAt
    ) {
        Set<String> entities = TextSignals.entities(content);
        return new ExtractedMemory(
                memoryKey,
                inferType(content, type),
                content,
                occurredAt,
                entities,
                List.of(),
                metadata);
    }

    private static MemoryType inferType(String content, MemoryType fallback) {
        if (fallback == MemoryType.WORKING) {
            return fallback;
        }
        if (PROCEDURAL.matcher(content).matches()) {
            return MemoryType.PROCEDURAL;
        }
        if (EPISODIC.matcher(content).matches()) {
            return MemoryType.EPISODIC;
        }
        return fallback == null ? MemoryType.SEMANTIC : fallback;
    }

    private static boolean looksLikePureQuestion(String content) {
        String trimmed = content.trim();
        return (trimmed.endsWith("?") || trimmed.endsWith("？")) && trimmed.length() < 160;
    }
}
