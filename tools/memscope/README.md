# MemScope

**Languages:** English · [简体中文](#简体中文)

MemScope is a provider-neutral CLI for measuring memory-system behavior across lifecycle phases. The same YAML scenario can run against Java Agent Memory, Mem0 V3, or a deterministic in-process JSON baseline.

## Metrics and artifacts

- mean recall@k and precision@k;
- forbidden or conflicting memory hits;
- success at forgetting explicitly deleted facts;
- search p50 and p95 latency;
- estimated cost from a caller-supplied per-operation rate;
- two-run deltas from a previous `result.json`;
- `result.json`, self-contained `report.html`, and Shields-compatible `badge.json`.

## Build and run

From the repository root:

```bash
./mvnw -B -ntp -pl tools/memscope -am package

java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter json \
  --output-dir target/memscope \
  --min-recall 0.9 \
  --max-false-memories 0
```

The `json` adapter is an intentionally simple lexical baseline. It makes scenario and scoring changes reproducible without a service, model, or API key; it is not presented as a production memory implementation.

## Scenario format

```yaml
name: preference lifecycle
scope:
  userId: alice
  agentId: assistant
phases:
  - name: initial recall
    add:
      - id: theme-old
        content: Alice prefers light mode.
        memoryKey: preference.theme
    queries:
      - id: initial-theme
        query: Which theme does Alice prefer?
        topK: 3
        expected: [light mode]
        forbidden: [dark mode]
  - name: update and forget
    delete: [theme-old]
    add:
      - id: theme-new
        content: Alice now prefers dark mode.
        memoryKey: preference.theme
    queries:
      - id: updated-theme
        query: Which theme does Alice prefer now?
        expected: [dark mode]
        forbidden: [light mode]
        mustForget: [light mode]
```

`expected` entries contribute to recall and precision. `forbidden` entries count false/conflicting memories. `mustForget` entries measure whether deleted information remains retrievable.

## Java Agent Memory adapter

Start `memory-server`, then run:

```bash
java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter java \
  --base-url http://localhost:8080 \
  --output-dir target/memscope-java
```

The adapter uses `/api/v1/memories`, `/api/v1/memories/search`, and the delete endpoint. Scenario IDs become idempotency keys and service handles never enter the metric text corpus.

## Mem0 V3 adapter

The adapter follows Mem0's official V3 [add](https://docs.mem0.ai/api-reference/memory/add-memories) and [search](https://docs.mem0.ai/api-reference/memory/search-memories) APIs. Add operations are asynchronous, so MemScope polls the returned V1 Event endpoint for the created memory ID.

```bash
export MEM0_API_KEY='replace-with-a-test-project-key'

java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter mem0 \
  --api-key-env MEM0_API_KEY \
  --output-dir target/memscope-mem0 \
  --mem0-wait-seconds 90
```

Use a disposable test project and invented data. The API key is read from the named environment variable and is never written to reports.

## Compare runs and gate CI

```bash
java -jar tools/memscope/target/memscope.jar \
  --scenario scenario.yml \
  --adapter java \
  --baseline previous/result.json \
  --output-dir current \
  --min-recall 0.85 \
  --max-false-memories 0 \
  --max-p95-ms 250 \
  --cost-per-operation-usd 0.0002
```

MemScope returns exit code `2` when a configured quality or latency gate fails, `0` when gates pass, and another non-zero code for invalid input or adapter errors.

## Interpretation

Substring ground truth keeps the MVP transparent and reviewable but does not prove semantic correctness. Latency includes client-observed search time and depends on network and service state. Estimated cost is only as accurate as the caller-supplied rate. Publish the scenario, adapter version, service configuration, dataset, and raw `result.json` with any comparison.

---

<a id="简体中文"></a>

# 简体中文

MemScope 是一个与 Provider 无关的记忆系统评测 CLI。相同 YAML 生命周期场景可以运行在 Java Agent Memory、Mem0 V3 或进程内确定性 JSON Baseline 上。

## 指标与产物

- 平均 recall@k 和 precision@k；
- 禁止出现或冲突记忆的命中次数；
- 显式删除事实的遗忘成功率；
- 搜索 p50、p95 延迟；
- 根据调用方提供的单次操作价格估算成本；
- 与上一份 `result.json` 的两次运行差异；
- `result.json`、单文件 `report.html` 和兼容 Shields 的 `badge.json`。

## 构建与运行

在仓库根目录执行：

```bash
./mvnw -B -ntp -pl tools/memscope -am package

java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter json \
  --output-dir target/memscope \
  --min-recall 0.9 \
  --max-false-memories 0
```

`json` Adapter 是刻意保持简单的词法 Baseline，让场景和评分修改无需服务、模型或 API Key 即可复现；它不是生产记忆实现。

## 场景格式

```yaml
name: preference lifecycle
scope:
  userId: alice
  agentId: assistant
phases:
  - name: initial recall
    add:
      - id: theme-old
        content: Alice prefers light mode.
        memoryKey: preference.theme
    queries:
      - id: initial-theme
        query: Which theme does Alice prefer?
        topK: 3
        expected: [light mode]
        forbidden: [dark mode]
  - name: update and forget
    delete: [theme-old]
    add:
      - id: theme-new
        content: Alice now prefers dark mode.
        memoryKey: preference.theme
    queries:
      - id: updated-theme
        query: Which theme does Alice prefer now?
        expected: [dark mode]
        forbidden: [light mode]
        mustForget: [light mode]
```

`expected` 用于 recall/precision；`forbidden` 统计错误或冲突记忆；`mustForget` 判断已删除信息是否仍可召回。

## Java Agent Memory Adapter

启动 `memory-server` 后执行：

```bash
java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter java \
  --base-url http://localhost:8080 \
  --output-dir target/memscope-java
```

Adapter 调用 `/api/v1/memories`、`/api/v1/memories/search` 和删除接口。场景 ID 会成为幂等键，服务返回的 Handle 不会进入评测文本。

## Mem0 V3 Adapter

Adapter 遵循 Mem0 官方 V3 [Add](https://docs.mem0.ai/api-reference/memory/add-memories) 和 [Search](https://docs.mem0.ai/api-reference/memory/search-memories) API。Add 是异步操作，因此 MemScope 会轮询返回的 V1 Event 地址，直到取得 Memory ID。

```bash
export MEM0_API_KEY='replace-with-a-test-project-key'

java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter mem0 \
  --api-key-env MEM0_API_KEY \
  --output-dir target/memscope-mem0 \
  --mem0-wait-seconds 90
```

请使用一次性测试项目和虚构数据。API Key 只从指定环境变量读取，不写入报告。

## 对比运行并设置 CI 门禁

```bash
java -jar tools/memscope/target/memscope.jar \
  --scenario scenario.yml \
  --adapter java \
  --baseline previous/result.json \
  --output-dir current \
  --min-recall 0.85 \
  --max-false-memories 0 \
  --max-p95-ms 250 \
  --cost-per-operation-usd 0.0002
```

质量或延迟门禁失败时返回 `2`，通过时返回 `0`，输入或 Adapter 错误返回其他非零退出码。

## 如何解释

MVP 用子串 Ground Truth 保持透明和可评审，但不能证明完整语义正确性。延迟是客户端观察到的搜索耗时，会受网络和服务状态影响。估算成本取决于调用方提供的价格。发布任何对比时，应同时发布场景、Adapter 版本、服务配置、数据集和原始 `result.json`。

[返回英文顶部](#memscope)
