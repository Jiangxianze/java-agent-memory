# Java Agent Memory

[![CI](https://github.com/Jiangxianze/java-agent-memory/actions/workflows/ci.yml/badge.svg)](https://github.com/Jiangxianze/java-agent-memory/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/Jiangxianze/java-agent-memory?style=social)](https://github.com/Jiangxianze/java-agent-memory/stargazers)

**Languages:** English · [简体中文](#简体中文)

[Architecture](docs/architecture.md) · [API examples](docs/api.md)

An explainable, multi-level memory engine for Java AI agents.

Java Agent Memory gives Spring applications a small domain API for storing and
recalling working, semantic, episodic, and procedural memories. It runs with no
external service for local development, then switches to Redis + Milvus without
changing application code.

> Status: early alpha. The public API is usable, but compatibility is not yet
> guaranteed before `1.0`.

## Why this project?

- **Java and Spring native** — Java 17+, Spring Boot 4, and Spring AI 2.
- **Zero-infrastructure quick start** — deterministic local embeddings and
  in-memory stores; no API key or LLM is required.
- **Real memory tiers** — working memory has TTL semantics; durable memories
  live in the vector store.
- **Explainable recall** — every result includes semantic, keyword, entity,
  recency, and working-memory scores.
- **Explicit write behavior** — choose `APPEND_ONLY`, `RECONCILE`, or `DIRECT`.
- **Auditable changes** — additions, supersessions, duplicate skips, and deletes
  are recorded as events.
- **Scoped by design** — isolate memories by tenant, user, agent, and session.
- **Provider-neutral core** — replace extraction, embedding, and storage through
  small Java interfaces.
- **Measured with MemScope** — run provider-neutral lifecycle scenarios and
  compare recall, precision, false memories, forgetting, latency, and cost.

## Quick start

Requirements: JDK 17+. Maven does not need to be installed.

```bash
./mvnw -B -ntp test
./mvnw -B -ntp -pl memory-server -am spring-boot:run
```

Open:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Health: <http://localhost:8080/actuator/health>

Add a memory:

```bash
curl -X POST http://localhost:8080/api/v1/memories \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-001' \
  -d '{
    "scope": {"userId": "alice", "agentId": "assistant"},
    "content": "Alice prefers dark mode.",
    "type": "SEMANTIC",
    "strategy": "RECONCILE",
    "memoryKey": "preference.theme"
  }'
```

Search and see why each memory matched:

```bash
curl -X POST http://localhost:8080/api/v1/memories/search \
  -H 'Content-Type: application/json' \
  -d '{
    "scope": {"userId": "alice", "agentId": "assistant"},
    "query": "Which interface theme should I use?",
    "topK": 5
  }'
```

The response includes a score breakdown:

```json
{
  "source": "LONG_TERM",
  "score": {
    "semantic": 0.71,
    "keyword": 0.12,
    "entity": 0.0,
    "recency": 0.99,
    "workingMemoryBoost": 0.0,
    "finalScore": 0.56,
    "matchedEntities": []
  }
}
```

## Production-shaped local stack

The distributed profile uses Redis for working memory, idempotency, entity
indexes, and event streams, plus Milvus for durable vector memory.

```bash
docker compose up --build
```

The API is then available at <http://localhost:8080>. The compose stack is for
local development: all published ports bind to `127.0.0.1`, and its default
credentials must not be used in production.

To run the Java process outside Docker:

```bash
docker compose up -d redis etcd minio milvus
SPRING_PROFILES_ACTIVE=distributed ./mvnw -B -ntp \
  -pl memory-server -am spring-boot:run
```

## Memory model

| Type | Purpose | Storage |
|---|---|---|
| `WORKING` | Current task and conversation context | Redis/in-memory, with TTL |
| `SEMANTIC` | Facts, preferences, and durable knowledge | Milvus/in-memory |
| `EPISODIC` | Time-bound experiences and events | Milvus/in-memory |
| `PROCEDURAL` | Habits, workflows, and operating preferences | Milvus/in-memory |

Write strategies:

- `APPEND_ONLY` keeps independent history.
- `RECONCILE` replaces the active value sharing the same `memoryKey` and emits
  supersession events.
- `DIRECT` stores caller-provided content without LLM extraction.

## Architecture

```mermaid
flowchart LR
    App[Java agent / REST client] --> API[AgentMemory API]
    API --> Extract[Heuristic or Spring AI extractor]
    API --> Rank[Explainable hybrid ranker]
    API --> Working[WorkingMemoryStore]
    API --> LongTerm[LongTermMemoryStore]
    API --> Events[MemoryEventStore]
    API --> Graph[EntityGraphStore]
    Working --> Redis[(Redis)]
    Events --> Redis
    Graph --> Redis
    LongTerm --> Milvus[(Milvus)]
```

There are no required relational tables. In embedded mode all ports use local
in-memory implementations. In distributed mode Redis and Milvus implement the
same ports. See [the architecture document](docs/architecture.md) for storage
keys, consistency choices, and extension points.

## Java integration

Until artifacts are published, install the modules from source:

```bash
./mvnw -B -ntp install
```

Then add the starter:

```xml
<dependency>
  <groupId>io.github.javaagentmemory</groupId>
  <artifactId>memory-spring-boot-starter</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Inject the domain API:

```java
@Service
class PersonalizationService {
    private final AgentMemory memories;

    PersonalizationService(AgentMemory memories) {
        this.memories = memories;
    }
}
```

All storage and model integrations are ports in `memory-core`; applications can
provide their own Spring beans to replace any default adapter.

## How is it different from Mem0?

This project is inspired by the memory-layer category that Mem0 helped
popularize. It is an independent implementation and shares no Mem0 source code.

| Question | Java Agent Memory | Mem0 |
|---|---|---|
| Best fit | JVM/Spring services and embedded Java libraries | Python/TypeScript ecosystems and API-first use |
| Local start | Built-in deterministic mode, no model or database | Rich provider configuration; default flow uses an LLM and embeddings |
| Retrieval visibility | Component scores are part of the result contract | Behavior and returned ranking data vary by mode/backend |
| Memory lifecycle | Four first-class cognitive types, TTL, write strategy, audit events | General memory API with broader platform features |
| Storage reference stack | Redis + Milvus | Much broader provider and vector-store ecosystem |
| Maturity | Early alpha | Established project, hosted platform, and larger community |

Choose Java Agent Memory when the memory engine should live naturally inside a
Spring application and transparent ranking/lifecycle behavior matters. Choose
Mem0 when provider breadth, its managed platform, or its mature ecosystem is
more important.

## Evaluate memory with MemScope

[`tools/memscope`](tools/memscope) is a provider-neutral evaluation CLI included
in this repository. It runs YAML memory lifecycle scenarios against Java Agent
Memory, Mem0 V3, or a deterministic JSON baseline.

```bash
./mvnw -B -ntp -pl tools/memscope -am package
java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter json \
  --output-dir target/memscope \
  --min-recall 0.9
```

Every run writes `result.json`, a self-contained `report.html`, and a Shields
compatible `badge.json`. Pass `--baseline previous/result.json` to calculate
deltas between two runs. See the [MemScope README](tools/memscope/README.md) for
Java Agent Memory and Mem0 REST examples.

## Modules

| Module | Responsibility |
|---|---|
| `memory-core` | Domain model, ports, engine, embedded implementations |
| `memory-provider-spring-ai` | Spring AI chat and embedding adapters |
| `memory-store-redis` | Working memory, graph index, events, idempotency |
| `memory-store-milvus` | Long-term vector memory |
| `memory-spring-boot-starter` | Auto-configuration and properties |
| `memory-server` | REST API, Swagger UI, actuator endpoints |
| `tools/memscope` | Provider-neutral memory quality, lifecycle, latency, and cost evaluation CLI |

## Roadmap

- asynchronous extraction with a Redis Stream worker and retry/dead-letter flow
- pluggable rerankers and production embedding examples
- expand the public MemScope dataset and publish reproducible provider runs
- MCP server adapter
- batch import/export and retention policies
- Testcontainers integration suite for Redis and Milvus

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).
Security reports should follow [SECURITY.md](SECURITY.md).

## License

Apache License 2.0. See [LICENSE](LICENSE).

---

<a id="简体中文"></a>

# 简体中文

[架构说明](docs/architecture.md) · [API 示例](docs/api.md)

一个面向 Java AI Agent 的可解释、多层记忆引擎。

它可以直接嵌入 Spring 应用：本地开发不需要 Redis、Milvus、LLM 或 API
Key；需要持久化和扩展时，切换配置即可使用 Redis + Milvus。

> 当前状态：早期 Alpha。核心能力可以使用，但 `1.0` 前暂不承诺 API 完全兼容。

## 核心特点

- Java 17+、Spring Boot 4、Spring AI 2 原生实现。
- `WORKING`、`SEMANTIC`、`EPISODIC`、`PROCEDURAL` 四种记忆类型。
- 工作记忆支持 TTL，长期记忆进入向量库。
- 检索结果返回语义、关键词、实体、时效性和工作记忆加权明细。
- `APPEND_ONLY`、`RECONCILE`、`DIRECT` 三种写入策略。
- 创建、替换、重复跳过、删除都有审计事件。
- tenant/user/agent/session 四级作用域隔离。
- 核心层只依赖 Java，可替换模型、向量库和存储实现。
- 内置 MemScope，可用统一场景比较召回、精度、错误记忆、遗忘、延迟和成本。

## 一分钟运行

需要 JDK 17+，不需要提前安装 Maven：

```bash
./mvnw -B -ntp test
./mvnw -B -ntp -pl memory-server -am spring-boot:run
```

然后访问：

- Swagger：<http://localhost:8080/swagger-ui.html>
- 健康检查：<http://localhost:8080/actuator/health>

写入一条长期偏好：

```bash
curl -X POST http://localhost:8080/api/v1/memories \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: demo-001' \
  -d '{
    "scope": {"userId": "alice", "agentId": "assistant"},
    "content": "Alice 喜欢深色主题。",
    "type": "SEMANTIC",
    "strategy": "RECONCILE",
    "memoryKey": "preference.theme"
  }'
```

搜索并查看召回原因：

```bash
curl -X POST http://localhost:8080/api/v1/memories/search \
  -H 'Content-Type: application/json' \
  -d '{
    "scope": {"userId": "alice", "agentId": "assistant"},
    "query": "应该使用什么界面主题？",
    "topK": 5
  }'
```

## Redis 和 Milvus 怎么分工？

这个项目不强制使用关系型数据库，也没有必须创建的业务表。

| 组件 | 保存内容 |
|---|---|
| Redis | 工作记忆、TTL、幂等结果、实体倒排索引、记忆审计事件流 |
| Milvus | 长期记忆正文、向量和检索元数据 |
| 内存实现 | 零依赖开发和单元测试，进程退出后数据消失 |

启动完整本地栈：

```bash
docker compose up --build
```

Compose 仅用于本地开发，端口只绑定 `127.0.0.1`，其中的默认凭据不能用于生产。

## 与 Mem0 的区别

Java Agent Memory 不是 Mem0 的 Java 翻译版，也没有复制它的代码。它更适合：

- 希望直接在 Java/Spring 进程里调用，而不是再维护一个 Python 服务；
- 希望无模型、无数据库先跑起来；
- 希望每次召回都能看到分数由什么组成；
- 希望明确区分短期、事实、事件和流程记忆；
- 希望使用 `memoryKey` 做可审计的事实替换。

同时也要实事求是：Mem0 的生态、模型/向量库适配数量、托管平台和社区成熟度
目前更强。本项目的目标是在 Java 原生体验和可解释生命周期上形成清晰优势，
而不是宣称在所有场景都更好。

## 使用 MemScope 评测记忆

仓库中的 [`tools/memscope`](tools/memscope) 是一个与 Provider 无关的评测 CLI，
可把同一份 YAML 生命周期场景运行在 Java Agent Memory、Mem0 V3 或确定性 JSON
Baseline 上。

```bash
./mvnw -B -ntp -pl tools/memscope -am package
java -jar tools/memscope/target/memscope.jar \
  --scenario tools/memscope/examples/preferences.yml \
  --adapter json \
  --output-dir target/memscope \
  --min-recall 0.9
```

每次运行生成 `result.json`、单文件 `report.html` 和兼容 Shields 的
`badge.json`。传入 `--baseline previous/result.json` 可以计算两次运行的差异。
Java Agent Memory 与 Mem0 REST 用法见 [MemScope README](tools/memscope/README.md)。

## 接下来

- Redis Stream 异步提取、重试和死信队列
- 可插拔 reranker 与生产级 embedding 示例
- 扩充公开 MemScope 数据集并发布可复现的 Provider 对比结果
- MCP Server
- 批量导入导出与保留策略
- Redis、Milvus Testcontainers 集成测试

详细设计见 [架构文档](docs/architecture.md)，接口请求见
[API 示例](docs/api.md)。项目使用 [Apache License 2.0](LICENSE)。

[返回英文顶部](#java-agent-memory) · [独立中文 README](README.zh-CN.md)
