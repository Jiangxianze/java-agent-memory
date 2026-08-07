package io.github.javaagentmemory.memscope;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MemScopeRunner {

    public RunReport run(Scenario scenario, MemoryAdapter adapter, double costPerOperationUsd, RunReport baseline)
            throws Exception {
        Instant startedAt = Instant.now();
        long runStarted = System.nanoTime();
        int operations = 0;
        Map<String, String> handles = new HashMap<>();
        List<RunReport.QueryEvaluation> evaluations = new ArrayList<>();

        for (Scenario.Phase phase : scenario.phases()) {
            for (Scenario.MemoryInput memory : phase.add()) {
                handles.put(memory.id(), adapter.add(scenario.scope(), memory));
                operations++;
            }
            for (String id : phase.delete()) {
                String handle = handles.get(id);
                if (handle == null) {
                    throw new IllegalArgumentException("phase " + phase.name() + " deletes unknown memory id " + id);
                }
                adapter.delete(scenario.scope(), handle);
                operations++;
            }
            for (Scenario.QueryCase queryCase : phase.queries()) {
                long searchStarted = System.nanoTime();
                List<String> retrieved = adapter.search(
                        scenario.scope(), queryCase.query(), queryCase.effectiveTopK());
                double latencyMs = (System.nanoTime() - searchStarted) / 1_000_000.0;
                operations++;
                evaluations.add(evaluate(phase.name(), queryCase, retrieved, latencyMs));
            }
        }

        RunReport.Metrics metrics = aggregate(evaluations);
        double estimatedCost = operations * costPerOperationUsd;
        RunReport.Diff diff = baseline == null ? null : diff(metrics, estimatedCost, baseline);
        return new RunReport("1", scenario.name(), adapter.name(), startedAt.toString(),
                (System.nanoTime() - runStarted) / 1_000_000,
                operations, estimatedCost, metrics, evaluations, diff);
    }

    private RunReport.QueryEvaluation evaluate(
            String phase,
            Scenario.QueryCase queryCase,
            List<String> retrieved,
            double latencyMs) {
        List<String> normalized = retrieved.stream().map(this::normalize).toList();
        int expectedHits = 0;
        for (String expected : queryCase.expected()) {
            if (contains(normalized, expected)) expectedHits++;
        }
        int relevantResults = 0;
        for (String result : normalized) {
            if (queryCase.expected().stream().map(this::normalize).anyMatch(result::contains)) {
                relevantResults++;
            }
        }
        int falseMemories = 0;
        for (String forbidden : queryCase.forbidden()) {
            if (contains(normalized, forbidden)) falseMemories++;
        }
        int forgottenHits = 0;
        for (String forgotten : queryCase.mustForget()) {
            if (contains(normalized, forgotten)) forgottenHits++;
        }
        double recall = queryCase.expected().isEmpty()
                ? 1.0 : (double) expectedHits / queryCase.expected().size();
        double precision = retrieved.isEmpty()
                ? (queryCase.expected().isEmpty() ? 1.0 : 0.0)
                : (double) relevantResults / retrieved.size();
        return new RunReport.QueryEvaluation(phase, queryCase.id(), queryCase.effectiveTopK(),
                retrieved, recall, precision, falseMemories, queryCase.mustForget().size(), forgottenHits, latencyMs);
    }

    private RunReport.Metrics aggregate(List<RunReport.QueryEvaluation> evaluations) {
        if (evaluations.isEmpty()) {
            return new RunReport.Metrics(1, 1, 0, 0, 1, 0, 0);
        }
        double recall = evaluations.stream().mapToDouble(RunReport.QueryEvaluation::recall).average().orElse(0);
        double precision = evaluations.stream().mapToDouble(RunReport.QueryEvaluation::precision).average().orElse(0);
        int falseMemories = evaluations.stream().mapToInt(RunReport.QueryEvaluation::falseMemories).sum();
        long conflictCases = evaluations.stream().filter(item -> item.falseMemories() > 0).count();
        int forgottenHits = evaluations.stream().mapToInt(RunReport.QueryEvaluation::forgottenHits).sum();
        List<Double> latencies = evaluations.stream().map(RunReport.QueryEvaluation::latencyMs)
                .sorted(Comparator.naturalOrder()).toList();
        return new RunReport.Metrics(
                recall,
                precision,
                falseMemories,
                (double) conflictCases / evaluations.size(),
                1.0 - ((double) forgottenHits / Math.max(1, forgottenExpectations(evaluations))),
                percentile(latencies, 0.50),
                percentile(latencies, 0.95));
    }

    private int forgottenExpectations(List<RunReport.QueryEvaluation> evaluations) {
        return evaluations.stream().mapToInt(RunReport.QueryEvaluation::forgottenExpected).sum();
    }

    private double percentile(List<Double> sorted, double percentile) {
        if (sorted.isEmpty()) return 0;
        int index = (int) Math.ceil(percentile * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private RunReport.Diff diff(RunReport.Metrics current, double cost, RunReport baseline) {
        RunReport.Metrics before = baseline.metrics();
        return new RunReport.Diff(
                current.recallAtK() - before.recallAtK(),
                current.precisionAtK() - before.precisionAtK(),
                current.falseMemories() - before.falseMemories(),
                current.conflictRate() - before.conflictRate(),
                current.forgettingSuccess() - before.forgettingSuccess(),
                current.p95LatencyMs() - before.p95LatencyMs(),
                cost - baseline.estimatedCostUsd());
    }

    private boolean contains(List<String> results, String expected) {
        String needle = normalize(expected);
        return results.stream().anyMatch(result -> result.contains(needle));
    }

    private String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
