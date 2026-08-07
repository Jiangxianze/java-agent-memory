package io.github.javaagentmemory.memscope;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.Callable;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "memscope", mixinStandardHelpOptions = true, version = "MemScope 0.1.0",
        description = "Evaluate memory quality, forgetting, latency, and estimated cost.")
public final class MemScopeCommand implements Callable<Integer> {

    @Option(names = {"-s", "--scenario"}, required = true)
    private Path scenarioPath;

    @Option(names = "--adapter", defaultValue = "json", description = "json, java, or mem0")
    private String adapterName;

    @Option(names = "--base-url", description = "Memory service base URL")
    private String baseUrl;

    @Option(names = "--api-key-env", defaultValue = "MEM0_API_KEY")
    private String apiKeyEnv;

    @Option(names = {"-o", "--output-dir"}, defaultValue = "memscope-results")
    private Path outputDirectory;

    @Option(names = "--baseline", description = "Previous result.json for delta calculation")
    private Path baselinePath;

    @Option(names = "--cost-per-operation-usd", defaultValue = "0")
    private double costPerOperationUsd;

    @Option(names = "--min-recall", defaultValue = "0")
    private double minRecall;

    @Option(names = "--max-false-memories", defaultValue = "2147483647")
    private int maxFalseMemories;

    @Option(names = "--max-p95-ms", description = "Optional p95 latency gate")
    private Double maxP95Ms;

    @Option(names = "--mem0-wait-seconds", defaultValue = "60")
    private int mem0WaitSeconds;

    @Override
    public Integer call() throws Exception {
        validateOptions();
        Scenario scenario = new ObjectMapper(new YAMLFactory()).readValue(scenarioPath.toFile(), Scenario.class);
        ReportFiles reports = new ReportFiles();
        RunReport baseline = baselinePath == null ? null : reports.read(baselinePath);
        try (MemoryAdapter adapter = adapter()) {
            RunReport report = new MemScopeRunner().run(scenario, adapter, costPerOperationUsd, baseline);
            reports.write(outputDirectory, report);
            printSummary(report);
            boolean failed = report.metrics().recallAtK() < minRecall
                    || report.metrics().falseMemories() > maxFalseMemories
                    || (maxP95Ms != null && report.metrics().p95LatencyMs() > maxP95Ms);
            return failed ? 2 : 0;
        }
    }

    private MemoryAdapter adapter() {
        return switch (adapterName.toLowerCase(Locale.ROOT)) {
            case "json" -> new JsonBaselineAdapter();
            case "java", "java-agent-memory" -> new JavaAgentMemoryAdapter(
                    baseUrl == null ? "http://localhost:8080" : baseUrl);
            case "mem0" -> {
                String apiKey = System.getenv(apiKeyEnv);
                if (apiKey == null || apiKey.isBlank()) {
                    throw new IllegalArgumentException("Mem0 API key environment variable is missing: " + apiKeyEnv);
                }
                yield new Mem0Adapter(baseUrl == null ? "https://api.mem0.ai" : baseUrl,
                        apiKey, Duration.ofSeconds(mem0WaitSeconds));
            }
            default -> throw new IllegalArgumentException("unknown adapter: " + adapterName);
        };
    }

    private void validateOptions() {
        if (minRecall < 0 || minRecall > 1) throw new IllegalArgumentException("min-recall must be between 0 and 1");
        if (maxFalseMemories < 0) throw new IllegalArgumentException("max-false-memories must be non-negative");
        if (maxP95Ms != null && maxP95Ms < 0) throw new IllegalArgumentException("max-p95-ms must be non-negative");
        if (costPerOperationUsd < 0) throw new IllegalArgumentException("cost-per-operation-usd must be non-negative");
        if (mem0WaitSeconds < 1 || mem0WaitSeconds > 600) throw new IllegalArgumentException("mem0-wait-seconds must be between 1 and 600");
    }

    private void printSummary(RunReport report) {
        System.out.printf(Locale.ROOT,
                "MemScope %s on %s: recall@k=%.3f precision@k=%.3f false=%d forgetting=%.3f p95=%.3fms cost=$%.4f%n",
                report.scenario(), report.adapter(), report.metrics().recallAtK(), report.metrics().precisionAtK(),
                report.metrics().falseMemories(), report.metrics().forgettingSuccess(),
                report.metrics().p95LatencyMs(), report.estimatedCostUsd());
        System.out.println("Reports: " + outputDirectory.resolve("result.json") + ", "
                + outputDirectory.resolve("report.html") + ", " + outputDirectory.resolve("badge.json"));
    }
}
