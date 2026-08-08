# Java Agent Memory

**语言：** [English](README.md) · 简体中文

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
