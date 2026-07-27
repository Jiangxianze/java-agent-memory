# REST API examples

The development server listens on `http://localhost:8080`.

## Add direct content

```http
POST /api/v1/memories
Content-Type: application/json
Idempotency-Key: request-123

{
  "scope": {
    "tenantId": "demo",
    "userId": "alice",
    "agentId": "assistant"
  },
  "content": "Alice prefers concise technical answers.",
  "type": "SEMANTIC",
  "strategy": "RECONCILE",
  "memoryKey": "preference.answer-style",
  "metadata": {
    "channel": "chat"
  }
}
```

`Idempotency-Key` is optional. Reusing it within the configured idempotency TTL
returns the original result without writing again.

## Add a conversation

```http
POST /api/v1/memories
Content-Type: application/json

{
  "scope": {
    "userId": "alice",
    "sessionId": "session-42"
  },
  "messages": [
    {
      "role": "USER",
      "content": "I usually review the test report before merging.",
      "createdAt": "2026-07-20T10:00:00Z"
    },
    {
      "role": "ASSISTANT",
      "content": "Understood."
    }
  ],
  "strategy": "APPEND_ONLY"
}
```

With the heuristic extractor, standalone questions are ignored and obvious
procedure/event signals select a memory type. With a configured Spring AI
`ChatModel`, set `agent-memory.extractor=spring-ai` for structured extraction.

## Add working memory

```http
POST /api/v1/memories
Content-Type: application/json

{
  "scope": {
    "userId": "alice",
    "agentId": "assistant",
    "sessionId": "session-42"
  },
  "content": "The current task is preparing release notes.",
  "type": "WORKING",
  "workingTtlSeconds": 7200
}
```

## Search

```http
POST /api/v1/memories/search
Content-Type: application/json

{
  "scope": {
    "userId": "alice",
    "agentId": "assistant"
  },
  "query": "How should I answer and what is the current task?",
  "topK": 5,
  "types": ["SEMANTIC", "PROCEDURAL", "WORKING"],
  "includeWorking": true
}
```

`asOf` can be supplied as an ISO-8601 timestamp to make TTL and recency
evaluation deterministic.

## Build prompt context

```http
POST /api/v1/context
Content-Type: application/json

{
  "scope": {
    "userId": "alice",
    "agentId": "assistant"
  },
  "query": "What should the assistant remember?",
  "topK": 5
}
```

The response is a compact `<memory-context>` block suitable for inclusion in a
larger prompt. Treat stored memory as untrusted data and keep it separated from
system instructions.

## Fetch, audit, and delete

```http
GET /api/v1/memories/{memoryId}
GET /api/v1/memories/{memoryId}/history
DELETE /api/v1/memories/{memoryId}
```

Interactive schemas and response examples are available from Swagger UI at
`/swagger-ui.html`; the OpenAPI document is served at `/v3/api-docs`.
