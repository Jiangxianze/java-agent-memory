# Architecture

Java Agent Memory uses ports and adapters so the memory behavior is independent
from Spring, Redis, Milvus, and any model provider.

## Write path

```mermaid
sequenceDiagram
    participant C as Caller
    participant M as AgentMemory
    participant X as MemoryExtractor
    participant W as Working store
    participant L as Long-term store
    participant G as Entity index
    participant E as Event store

    C->>M: add(command)
    M->>M: idempotency check
    M->>X: extract(command)
    X-->>M: typed memories
    M->>M: duplicate/reconcile decision
    alt WORKING
        M->>W: save with TTL
    else durable type
        M->>L: save content + vector metadata
    end
    M->>G: link entities
    M->>E: append audit event
    M-->>C: per-memory write results
```

`APPEND_ONLY` never removes an existing fact. `RECONCILE` looks up the active
memory with the same scope and `memoryKey`, removes it from active retrieval,
and records a supersession event before saving the replacement. `DIRECT`
bypasses LLM extraction but still applies duplicate handling and auditing.

The current engine performs this path synchronously. A Redis Stream ingestion
worker with retry and dead-letter handling is planned; it is not claimed as an
implemented feature.

## Read path

1. Fetch vector candidates from the long-term store.
2. Expand candidates through matching entity indexes.
3. Add non-expired working-memory candidates when requested.
4. Merge duplicates by memory ID.
5. Rank with a transparent weighted score.

The default final score is:

```text
0.55 × semantic
+ 0.15 × keyword overlap
+ 0.15 × entity overlap
+ 0.15 × recency
+ 0.10 working-memory boost
```

The result contract returns every component. Applications can tune the weights
under `agent-memory.retrieval`.

## Scope isolation

Every operation carries a `MemoryScope`:

```text
tenantId + userId + agentId + sessionId
```

At least one of user, agent, or session is required. The storage key is a
truncated SHA-256 digest of the normalized scope. The raw scope remains part of
the memory record so callers can inspect ownership.

Scope equality is exact. A memory stored for a user and a particular agent is
not returned by a query for the same user without that agent. Applications that
need inheritance should issue explicit queries for each desired scope and merge
the results according to their authorization rules.

## Embedded storage

Embedded mode uses thread-safe in-process implementations:

- working memories are kept until their TTL expires;
- durable memories and vectors are held in maps;
- embeddings use deterministic multilingual token hashing;
- extraction uses conservative heuristics;
- audit events, entity indexes, and idempotency entries are local.

This mode is intended for tests, demos, and low-risk local usage. It is not
durable across restarts and hashing embeddings are not a replacement for a
production embedding model.

## Distributed storage

Redis holds operational and short-lived data:

| Key shape | Data structure | Purpose |
|---|---|---|
| `jam:working:item:{id}` | string/JSON | working-memory record with TTL |
| `jam:working:scope:{scope}` | sorted set | recent working-memory index |
| `jam:entity:{scope}:{entity}` | set | entity-to-memory index |
| `jam:memory-entities:{id}` | set | reverse index for unlinking |
| `jam:memory-events` | stream | global append-only audit feed |
| `jam:history:{id}` | list | per-memory history |
| `jam:idempotency:{scope}:{key}` | string/JSON | cached add result |

Milvus stores durable memory content, embeddings, and metadata used for exact
scope/type filtering. The reference configuration uses COSINE distance and an
HNSW index.

There is no required SQL database. Deployments that need stronger
multi-resource transactions can implement the core ports with their preferred
database or add an outbox adapter.

## Extension points

The `memory-core` module defines:

- `MemoryExtractor`
- `EmbeddingProvider`
- `WorkingMemoryStore`
- `LongTermMemoryStore`
- `MemoryEventStore`
- `EntityGraphStore`
- `IdempotencyStore`

The Spring Boot starter uses `@ConditionalOnMissingBean`, so defining an
application bean for one of these interfaces replaces the default adapter.

## Security boundaries

The library enforces scope matching, but the example server intentionally does
not implement identity authentication. A production service must derive tenant
and user scope from a trusted identity, not accept arbitrary caller-provided
scope values. Put the server behind authentication, authorization, TLS, request
limits, and an audit retention policy.
