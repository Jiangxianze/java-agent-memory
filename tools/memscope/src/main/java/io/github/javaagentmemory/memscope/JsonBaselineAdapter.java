package io.github.javaagentmemory.memscope;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class JsonBaselineAdapter implements MemoryAdapter {

    private static final Pattern TOKEN = Pattern.compile("[^\\p{L}\\p{N}]+");
    private final Map<String, String> memories = new LinkedHashMap<>();

    @Override
    public String name() {
        return "json-baseline";
    }

    @Override
    public String add(Scenario.Scope scope, Scenario.MemoryInput memory) {
        memories.put(memory.id(), memory.content());
        return memory.id();
    }

    @Override
    public void delete(Scenario.Scope scope, String handle) {
        memories.remove(handle);
    }

    @Override
    public List<String> search(Scenario.Scope scope, String query, int topK) {
        Set<String> queryTokens = tokens(query);
        List<ScoredMemory> scored = new ArrayList<>();
        memories.forEach((id, content) -> {
            Set<String> memoryTokens = tokens(content);
            long overlap = queryTokens.stream().filter(memoryTokens::contains).count();
            double score = queryTokens.isEmpty() ? 0 : (double) overlap / queryTokens.size();
            scored.add(new ScoredMemory(id, content, score));
        });
        return scored.stream()
                .sorted(Comparator.comparingDouble(ScoredMemory::score).reversed()
                        .thenComparing(ScoredMemory::id))
                .limit(topK)
                .map(ScoredMemory::content)
                .toList();
    }

    private Set<String> tokens(String value) {
        return TOKEN.splitAsStream(value.toLowerCase(Locale.ROOT))
                .filter(token -> !token.isBlank())
                .collect(Collectors.toSet());
    }

    private record ScoredMemory(String id, String content, double score) {
    }
}
