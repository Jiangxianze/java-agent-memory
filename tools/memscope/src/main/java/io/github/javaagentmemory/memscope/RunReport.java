package io.github.javaagentmemory.memscope;

import java.util.List;

public record RunReport(
        String schemaVersion,
        String scenario,
        String adapter,
        String startedAt,
        long durationMs,
        int operations,
        double estimatedCostUsd,
        Metrics metrics,
        List<QueryEvaluation> queries,
        Diff diff) {

    public RunReport {
        queries = List.copyOf(queries);
    }

    public record Metrics(
            double recallAtK,
            double precisionAtK,
            int falseMemories,
            double conflictRate,
            double forgettingSuccess,
            double p50LatencyMs,
            double p95LatencyMs) {
    }

    public record QueryEvaluation(
            String phase,
            String id,
            int topK,
            List<String> retrieved,
            double recall,
            double precision,
            int falseMemories,
            int forgottenExpected,
            int forgottenHits,
            double latencyMs) {
        public QueryEvaluation {
            retrieved = List.copyOf(retrieved);
        }
    }

    public record Diff(
            double recallDelta,
            double precisionDelta,
            int falseMemoriesDelta,
            double conflictRateDelta,
            double forgettingSuccessDelta,
            double p95LatencyDeltaMs,
            double estimatedCostDeltaUsd) {
    }
}
