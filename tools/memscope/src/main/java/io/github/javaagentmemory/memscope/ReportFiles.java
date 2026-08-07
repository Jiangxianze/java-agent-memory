package io.github.javaagentmemory.memscope;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

public final class ReportFiles {

    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public void write(Path outputDirectory, RunReport report) throws IOException {
        Files.createDirectories(outputDirectory);
        mapper.writeValue(outputDirectory.resolve("result.json").toFile(), report);
        Files.writeString(outputDirectory.resolve("report.html"), html(report), StandardCharsets.UTF_8);
        mapper.writeValue(outputDirectory.resolve("badge.json").toFile(), badge(report));
    }

    public RunReport read(Path path) throws IOException {
        return mapper.readValue(path.toFile(), RunReport.class);
    }

    private Map<String, Object> badge(RunReport report) {
        double recall = report.metrics().recallAtK();
        String color = recall >= 0.9 ? "brightgreen" : recall >= 0.75 ? "yellow" : "red";
        Map<String, Object> badge = new LinkedHashMap<>();
        badge.put("schemaVersion", 1);
        badge.put("label", "MemScope recall@k");
        badge.put("message", String.format(Locale.ROOT, "%.1f%%", recall * 100));
        badge.put("color", color);
        return badge;
    }

    private String html(RunReport report) {
        StringBuilder rows = new StringBuilder();
        for (RunReport.QueryEvaluation query : report.queries()) {
            rows.append("<tr><td>").append(escape(query.phase())).append("</td><td>")
                    .append(escape(query.id())).append("</td><td>")
                    .append(percent(query.recall())).append("</td><td>")
                    .append(percent(query.precision())).append("</td><td>")
                    .append(query.falseMemories()).append("</td><td>")
                    .append(query.forgottenHits()).append('/').append(query.forgottenExpected())
                    .append("</td><td>").append(number(query.latencyMs())).append(" ms</td></tr>");
        }
        RunReport.Metrics metrics = report.metrics();
        return """
                <!doctype html><html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <title>MemScope report</title><style>
                body{max-width:1100px;margin:40px auto;padding:0 20px;font:15px/1.5 system-ui;color:#172033;background:#f7f9fc}
                h1{margin-bottom:4px}.meta{color:#60708f}.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;margin:24px 0}
                .card{padding:16px;border:1px solid #dbe2ee;border-radius:10px;background:white}.value{font-size:24px;font-weight:700}
                table{width:100%%;border-collapse:collapse;background:white}th,td{padding:10px;border:1px solid #dbe2ee;text-align:left}th{background:#edf2f9}
                </style></head><body><h1>MemScope</h1><div class="meta">%s · %s · %s</div>
                <div class="grid"><div class="card"><div>Recall@k</div><div class="value">%s</div></div>
                <div class="card"><div>Precision@k</div><div class="value">%s</div></div>
                <div class="card"><div>False memories</div><div class="value">%d</div></div>
                <div class="card"><div>Forgetting success</div><div class="value">%s</div></div>
                <div class="card"><div>p50 / p95</div><div class="value">%s / %s ms</div></div>
                <div class="card"><div>Estimated cost</div><div class="value">$%s</div></div></div>
                <table><thead><tr><th>Phase</th><th>Query</th><th>Recall</th><th>Precision</th><th>False</th><th>Forgotten hits</th><th>Latency</th></tr></thead>
                <tbody>%s</tbody></table></body></html>
                """.formatted(
                escape(report.scenario()), escape(report.adapter()), escape(report.startedAt()),
                percent(metrics.recallAtK()), percent(metrics.precisionAtK()), metrics.falseMemories(),
                percent(metrics.forgettingSuccess()), number(metrics.p50LatencyMs()), number(metrics.p95LatencyMs()),
                number(report.estimatedCostUsd()), rows);
    }

    private String percent(double value) {
        return String.format(Locale.ROOT, "%.1f%%", value * 100);
    }

    private String number(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
