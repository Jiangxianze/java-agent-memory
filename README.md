# Java Agent Memory

[![CI](https://github.com/Jiangxianze/java-agent-memory/actions/workflows/ci.yml/badge.svg)](https://github.com/Jiangxianze/java-agent-memory/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/Jiangxianze/java-agent-memory?style=social)](https://github.com/Jiangxianze/java-agent-memory/stargazers)

**Languages:** English · [简体中文](README.zh-CN.md)

[Architecture](docs/architecture.md) · [API examples](docs/api.md)

An explainable, multi-level memory engine for Java AI agents.

Java Agent Memory gives Spring applications a small domain API for storing and
recalling working, semantic, episodic, and procedural memories. It runs with no
external service for local development, then switches to Redis + Milvus without
changing application code.

> Status: early alpha. The public API is usable, but compatibility is not yet
> guaranteed before `1.0`.

## Why this project?

- **Java and Spring native** — Java 21, Spring Boot 4, and Spring AI 2.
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

## Quick start

Requirements: JDK 21+. Maven does not need to be installed.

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

## Modules

| Module | Responsibility |
|---|---|
| `memory-core` | Domain model, ports, engine, embedded implementations |
| `memory-provider-spring-ai` | Spring AI chat and embedding adapters |
| `memory-store-redis` | Working memory, graph index, events, idempotency |
| `memory-store-milvus` | Long-term vector memory |
| `memory-spring-boot-starter` | Auto-configuration and properties |
| `memory-server` | REST API, Swagger UI, actuator endpoints |

## Roadmap

- asynchronous extraction with a Redis Stream worker and retry/dead-letter flow
- pluggable rerankers and production embedding examples
- evaluation dataset and recall/latency benchmark
- MCP server adapter
- batch import/export and retention policies
- Testcontainers integration suite for Redis and Milvus

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).
Security reports should follow [SECURITY.md](SECURITY.md).

## License

Apache License 2.0. See [LICENSE](LICENSE).
