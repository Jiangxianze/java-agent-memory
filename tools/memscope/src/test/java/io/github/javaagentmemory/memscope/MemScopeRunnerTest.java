package io.github.javaagentmemory.memscope;

import java.nio.file.Path;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class MemScopeRunnerTest {

    @Test
    void measuresRecallPrecisionConflictAndForgetting(@TempDir Path output) throws Exception {
        Scenario scenario = new ObjectMapper(new YAMLFactory()).readValue(
                Path.of("examples/preferences.yml").toFile(), Scenario.class);

        RunReport report = new MemScopeRunner().run(
                scenario, new JsonBaselineAdapter(), 0.001, null);
        new ReportFiles().write(output, report);

        assertThat(report.metrics().recallAtK()).isEqualTo(1.0);
        assertThat(report.metrics().precisionAtK()).isEqualTo(1.0);
        assertThat(report.metrics().falseMemories()).isZero();
        assertThat(report.metrics().forgettingSuccess()).isEqualTo(1.0);
        assertThat(report.estimatedCostUsd()).isEqualTo(report.operations() * 0.001);
        assertThat(output.resolve("result.json")).isRegularFile();
        assertThat(output.resolve("report.html")).content().contains("MemScope", "preference lifecycle");
        assertThat(output.resolve("badge.json")).content().contains("brightgreen");
    }

    @Test
    void computesDeltaAgainstPreviousRun() throws Exception {
        Scenario scenario = new ObjectMapper(new YAMLFactory()).readValue(
                Path.of("examples/preferences.yml").toFile(), Scenario.class);
        var runner = new MemScopeRunner();
        RunReport before = runner.run(scenario, new JsonBaselineAdapter(), 0, null);
        RunReport after = runner.run(scenario, new JsonBaselineAdapter(), 0, before);

        assertThat(after.diff()).isNotNull();
        assertThat(after.diff().recallDelta()).isZero();
        assertThat(after.diff().falseMemoriesDelta()).isZero();
    }
}
