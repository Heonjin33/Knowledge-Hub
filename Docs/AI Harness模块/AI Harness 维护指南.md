# AI Harness 维护指南

助教对话、文章问答、会话标题和入库标注都通过 `AiHarness` 调用模型。新增 AI 场景时，从应用层接入 `stream()` 或 `complete()`，提供本轮业务材料、系统提示、会话记忆和需要启用的能力。模型上下文由 Harness 组装。

## 目录和依赖

源码路径以 `src/main/java/org/example/knowledgehub/` 为根。

| 目录 | 放什么 |
| --- | --- |
| `ai/harness/` | `AiHarness` 公共入口和一次请求的装配流程。同步与流式调用复用消息准备逻辑。 |
| `ai/harness/api/` | `AiRequest`、角色消息、流事件、完整结果和可选的会话记忆接口。公共类型使用项目自己的数据结构。 |
| `ai/harness/adapter/langchain4j/` | 模型 Bean、LangChain4j 消息转换、流式回调适配、用量读取与旧 Redis 模型记忆适配。 |
| `ai/harness/capability/rag/` | RAG 装配、`RagOptions`、检索接口和引用结构。这里只负责增强本轮模型输入和返回来源。 |
| `ai/harness/context/` | 统一校验必需输入、给输出预留容量、分配 RAG 预算并按完整问答裁剪历史。 |
| `ai/application/tutor/` | 助教场景的 RAG 选项、标题和回答及引用落库。会话归属和 CRUD 由 `ChatConversationServiceImpl` 负责。 |
| `ai/application/article/` | 文章访问、首轮快照、会话重试回放和 Redis 条件提交。 |
| `ai/knowledge/search/` | `KnowledgeRetriever` 的 Qdrant HTTP 实现，助教和管理端试查共用。 |
| `ai/knowledge/ingestion/` | 解析、分块、标注和入库相关代码。标注通过 `AiHarness.complete()` 获取文本，业务解析与降级留在标注器。 |
| `src/main/resources/prompt/` | 助教和文章助手的提示词按场景建目录。通用执行适配器不加载具体场景的提示词。 |

Controller 负责 HTTP 和 SSE，应用服务负责业务流程，Harness 负责上下文管理和模型执行。通过 `AiConversationMemory` 提供有状态场景的历史和提交操作。LangChain4j 的 Redis 消息适配集中在 `RedisConversationMemory`，文章快照及其原子提交仍由文章应用的存储实现负责。

## 接入和扩展规则

1. **由应用决定启用能力。** 当前 RAG 通过 `AiRequest` 中的 `RagOptions` 启用。助教对话传入已有知识库、最多五条候选、`0.65` 阈值、注入模板和空召回提示。助教标题、文章问答、入库标注的请求均省略 RAG 选项。注册检索器 Bean 后，仍由每个请求显式选择是否使用它。
2. **把运行数据留在本轮。** 增强后的输入与实际放入模型的来源随同一次执行传递。成功无命中可注入场景的兜底提示，召回异常时沿用原问题生成。应用负责现有引用 JSON 的字段映射。新增能力时也要让调用状态随本轮请求传递，避免用问题文本或全局变量关联并发请求。
3. **明确运行完成与业务提交的边界。** `Delta` 是可见文本。Harness 在模型完成后先通过记忆接口提交回答，再发出 `Completed`。应用处理后续业务记录，Controller 最后发送 SSE `done`。模型失败和生成期间取消不会提交完整回答。阻塞存储操作使用阻塞任务调度器，上游取消取决于供应商是否提供取消句柄。
4. **从本次响应取用量。** `AiResult.totalTokens` 允许为空，表示供应商没有报告总用量。助教标题按既有字段要求将空值保存为 `0`。全局监控计数单独保留为指标来源。
5. **由 Harness 统一管理上下文。** 两个场景都先为输出和必需输入保留容量，再选用放得下的 RAG 增强内容和最近历史问答。必需输入超限时由 Harness 拒绝。预算沿用 UTF-8 字节估算，默认窗口读 `ai.harness.context-window-tokens`，文章助手继续支持现有窗口覆盖配置。模型输入裁剪和 Redis 保留窗口分别维护。
6. **按实际需求引入下一种能力。** 将来接入工具时，Harness 可集中负责工具筛选与执行，业务工具实现归属自己的领域。接入 MCP 时，将连接与协议实现放在适配层，应用按服务和具体工具选择允许的集合，执行前再按登录用户和资源范围校验。Skill 的指令、流程和工具依赖归应用层，实际授权由场景决定。当前运行的 Harness 能力为 RAG。

## 当前兼容约定

- 助教保留现有 SSE 文本和 `done` 帧、MySQL 历史与引用字段，以及 `chat-memory:` 前缀、Redis String 编码、现有 TTL 和记忆窗口。助教会在生成前记录这次送入模型的问题，会话标题继续沿用原 `default` 记忆 ID。
- 文章助手保留 `session`、文本、`done`、`error` 帧，保留文章快照、按用户和文章隔离、最近六轮、TTL、重试回放和条件提交。文章正文只加入本轮模型输入，保存的问答使用原有紧凑格式。
- 管理端召回试查复用现有 Qdrant HTTP 查询语义和原有响应字段。入库标注继续使用原提示词、结果解析和失败降级。

## 回归验证

```powershell
mvn '-Dtest=AiContextManagerTest,ArticleAssistantApiTest,TutorAssistantTest,RedisChatMemoryStoreConfigTest,ChunkMetadataAnnotatorTest,QdrantKnowledgeRetrieverTest' test
```

修改 Harness 后，至少用模型替身验证普通生成、带 RAG 生成、无命中、检索异常、模型失败、流取消、保存失败和本次用量。涉及并发状态时，要覆盖相同文本并发且完成顺序相反的情况。涉及版本、供应商或存储配置时，再用配置好的环境验证真实模型、Redis、MySQL 和 Qdrant 的联调链路。
