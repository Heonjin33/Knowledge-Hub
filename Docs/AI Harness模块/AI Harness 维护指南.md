# AI Harness 维护指南

助教对话、文章问答、会话标题和入库标注都通过 `AiHarness` 调用模型。新增 AI 场景时，从应用层接入 `stream()` 或 `complete()`，在应用代码里决定使用的提示词、历史和已有能力。

## 目录和依赖

源码路径以 `src/main/java/org/example/knowledgehub/` 为根。

| 目录 | 放什么 |
| --- | --- |
| `ai/harness/` | `AiHarness` 公共入口和一次请求的装配流程。同步与流式调用复用消息准备逻辑。 |
| `ai/harness/api/` | `AiRequest`、角色消息、流事件、完整结果和可选的会话记忆接口。公共类型使用项目自己的数据结构。 |
| `ai/harness/adapter/langchain4j/` | 模型 Bean、LangChain4j 消息转换、流式回调适配、上游取消和本次模型响应的用量读取。 |
| `ai/harness/capability/rag/` | RAG 装配、`RagOptions`、检索接口和引用结构。这里只负责增强本轮模型输入和返回来源。 |
| `ai/application/tutor/` | 助教场景的 RAG 选项、标题、旧 Redis 模型记忆和回答及引用落库。会话归属和 CRUD 由 `ChatConversationServiceImpl` 负责。 |
| `ai/application/article/` | 文章访问、输入预算、首轮快照、会话重试回放和 Redis 条件提交。 |
| `ai/knowledge/search/` | `KnowledgeRetriever` 的 Qdrant HTTP 实现，助教和管理端试查共用。 |
| `ai/knowledge/ingestion/` | 解析、分块、标注和入库相关代码。标注通过 `AiHarness.complete()` 获取文本，业务解析与降级留在标注器。 |
| `src/main/resources/prompt/` | 助教和文章助手的提示词按场景建目录。通用执行适配器不加载具体场景的提示词。 |

Controller 负责 HTTP 和 SSE，应用服务负责业务流程，Harness 负责执行。Harness 通过 `KnowledgeRetriever` 等接口使用外部能力。应用服务有旧 Redis 模型记忆要兼容时，把 SDK 的存储适配留在该场景目录，例如 `TutorChatMemory`。

## 接入和扩展规则

1. **由应用决定启用能力。** 当前 RAG 通过 `AiRequest` 中的 `RagOptions` 启用。助教对话传入已有知识库、最多五条候选、`0.65` 阈值、注入模板和空召回提示。助教标题、文章问答、入库标注的请求均省略 RAG 选项。注册检索器 Bean 后，仍由每个请求显式选择是否使用它。
2. **把运行数据留在本轮。** 增强后的输入与实际放入模型的来源随同一次执行传递。成功无命中可注入场景的兜底提示，召回异常时沿用原问题生成。应用负责现有引用 JSON 的字段映射。新增能力时也要让调用状态随本轮请求传递，避免用问题文本或全局变量关联并发请求。
3. **明确运行完成与业务提交的边界。** `Delta` 是可见文本，`Completed` 是模型成功完成的整轮结果。业务层在同一条流上处理完整结果并等待写入结果，再由 Controller 发送 SSE `done`。模型失败和生成期间取消的流不会产生 `Completed`。耗时的 Redis 和数据库写入放到阻塞任务调度器。流式能力对上游取消的支持取决于供应商是否提供取消句柄。
4. **从本次响应取用量。** `AiResult.totalTokens` 允许为空，表示供应商没有报告总用量。助教标题按既有字段要求将空值保存为 `0`。全局监控计数单独保留为指标来源。
5. **让上下文和持久化策略符合场景。** 文章助手优先给完整文章与本轮问题预留输入空间，剩余容量用于完整历史问答。助教继续沿用二十条消息窗口和现有 Redis 记忆格式。若将来需要改变记忆内容、截断顺序、Redis 键、SSE 格式或引用字段，先给出兼容和回归策略。
6. **按实际需求引入下一种能力。** 将来接入工具时，Harness 可集中负责工具筛选与执行，业务工具实现归属自己的领域。接入 MCP 时，将连接与协议实现放在适配层，应用按服务和具体工具选择允许的集合，执行前再按登录用户和资源范围校验。Skill 的指令、流程和工具依赖归应用层，实际授权由场景决定。当前运行的 Harness 能力为 RAG。

## 当前兼容约定

- 助教保留现有 SSE 文本和 `done` 帧、MySQL 历史与引用字段，以及 `chat-memory:` 前缀、Redis String 编码、现有 TTL 和记忆窗口。助教会在生成前记录这次送入模型的问题，会话标题继续沿用原 `default` 记忆 ID。
- 文章助手保留 `session`、文本、`done`、`error` 帧，保留文章快照、按用户和文章隔离、最近六轮、TTL、重试回放和条件提交。文章正文只加入本轮模型输入，保存的问答使用原有紧凑格式。
- 管理端召回试查复用现有 Qdrant HTTP 查询语义和原有响应字段。入库标注继续使用原提示词、结果解析和失败降级。

## 回归验证

```powershell
mvn '-Dtest=ArticleAssistantApiTest,TutorAssistantTest,RedisChatMemoryStoreConfigTest,ChunkMetadataAnnotatorTest,QdrantKnowledgeRetrieverTest' test
```

修改 Harness 后，至少用模型替身验证普通生成、带 RAG 生成、无命中、检索异常、模型失败、流取消、保存失败和本次用量。涉及并发状态时，要覆盖相同文本并发且完成顺序相反的情况。涉及版本、供应商或存储配置时，再用配置好的环境验证真实模型、Redis、MySQL 和 Qdrant 的联调链路。
