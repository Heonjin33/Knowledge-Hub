# RAG 知识库与 AI 对话融合开发沉淀

> 日期：2026-05-05  
> 模块：AI 助教智能辅导模块  
> 范围：RAG 文档上传、入库、列表查询、召回测试，以及将 RAG 能力接入 AI 助教对话

## 1. 开发目标

本次开发的目标是为 AI 助教补齐 RAG 知识库能力，使管理员可以上传知识文档并写入向量数据库，后续学生与 AI 助教对话时，系统可以在后端自动检索相关知识片段并作为补充信息提供给大模型。

对用户侧的设计约束是：**学生不需要知道 RAG 的存在**。因此 AI 对话前端不展示参考资料、不展示检索过程、不暴露“知识库”“向量数据库”“RAG”等实现细节。引用信息只在后端落库，便于后续排查和质量分析。

## 2. 本次完成的功能

### 2.1 RAG 知识文档管理

新增管理员知识库管理能力：

- 上传 docx 知识文档。
- 查询已上传的知识文档列表。
- 将指定文档解析、切片、向量化并写入 Qdrant。
- 通过测试问题验证向量库召回效果。
- 在文档表中记录上传状态、入库状态、切片数量、向量数量和失败原因。

核心文件：

- `src/main/java/org/example/knowledgehub/controller/RagAdminController.java`
- `src/main/java/org/example/knowledgehub/service/RagDocumentService.java`
- `src/main/java/org/example/knowledgehub/service/impl/RagDocumentServiceImpl.java`
- `src/main/java/org/example/knowledgehub/model/entity/RagDocument.java`
- `src/main/java/org/example/knowledgehub/model/dto/rag/RagSearchTestRequest.java`
- `src/main/java/org/example/knowledgehub/model/vo/rag/RagDocumentVO.java`
- `src/main/java/org/example/knowledgehub/model/vo/rag/RagSearchMatchVO.java`
- `sql/create_table_rag_document.sql`

### 2.2 RAG 管理前端

新增管理员端 RAG 管理页面，支持：

- 上传知识文档。
- 查看文档状态。
- 手动触发入库。
- 输入测试问题查看召回片段。

核心文件：

- `Knowledge-Hub-frontend/src/views/admin/rag.vue`
- `Knowledge-Hub-frontend/src/api/rag.ts`
- `Knowledge-Hub-frontend/src/types/rag.ts`
- `Knowledge-Hub-frontend/src/router/index.ts`
- `Knowledge-Hub-frontend/src/components/layout/MainLayout.vue`

### 2.3 RAG 配置

新增 `RagConfig`，统一管理：

- Embedding 模型配置。
- Qdrant 向量库配置。
- 召回数量和最低相似度阈值。

核心文件：

- `src/main/java/org/example/knowledgehub/ai/config/RagConfig.java`
- `src/main/resources/application.yml`
- `pom.xml`

### 2.4 AI 对话融合 RAG

AI 助教正式对话链路中接入 RAG 检索增强：

1. 用户发送问题。
2. 后端先用问题检索向量库。
3. 将召回片段作为隐藏补充信息注入给模型。
4. 模型流式生成回答。
5. 前端只接收 AI 回答文本，不感知 RAG 过程。
6. 后端在 AI 消息入库时，将本轮召回引用写入 `chat_message.reference_docs`。

核心文件：

- `src/main/java/org/example/knowledgehub/ai/AiChatGeneratorServiceFactory.java`
- `src/main/java/org/example/knowledgehub/ai/AiChatGeneratorFacade.java`
- `src/main/java/org/example/knowledgehub/ai/RagReferenceContext.java`
- `src/main/java/org/example/knowledgehub/service/ChatMessageService.java`
- `src/main/java/org/example/knowledgehub/service/impl/ChatMessageServiceImpl.java`
- `src/main/resources/prompt/AI-chat-System-Prompt.txt`

## 3. 数据库设计

### 3.1 RAG 文档表

`rag_document` 负责记录管理员上传的知识文档元数据和入库状态。

关键字段：

- `file_name`：服务端保存文件名。
- `original_name`：用户上传时的原始文件名。
- `file_path`：本地保存路径。
- `file_type`：当前仅支持 docx。
- `status`：入库状态，`0` 已上传，`1` 已入库，`2` 入库失败，`3` 入库中。
- `segment_count`：切片数量。
- `vector_count`：写入向量数量。
- `error_message`：入库失败原因。

### 3.2 AI 消息表引用字段

`chat_message.reference_docs` 已在 `sql/create_AI_chat.sql` 中预留，类型为 JSON。

本次实现中，只有 AI 回复消息在使用到召回片段时会写入该字段。用户消息和未命中知识片段的 AI 消息不写引用。

写入结构示例：

```json
[
  {
    "embeddingId": "b0f7...",
    "chunkId": 3,
    "documentId": 1,
    "documentTitle": "考研英语写作传统文化.docx",
    "content": "traditional culture 传统文化...",
    "score": 0.82
  }
]
```

其中：

- `embeddingId` 用于定位 Qdrant point。
- `chunkId` 对应文档切片序号。
- `documentId` 对应 `rag_document.id`。
- `documentTitle` 使用上传文档原名。
- `content` 是召回片段文本。
- `score` 是 Qdrant 返回的相似度分数。

## 4. 后端实现流程

### 4.1 文档上传

入口：`POST /admin/rag/documents/upload`

流程：

1. 校验管理员权限。
2. 校验文件非空、文件大小不超过 20MB。
3. 校验文件类型，目前仅支持 `docx`。
4. 使用 UUID 文件名保存到 `src/main/resources/documents/rag`。
5. 在 `rag_document` 中保存文档元数据，状态为已上传。

设计原因：

- 上传和入库拆开，避免大文件解析和 embedding 调用阻塞上传接口。
- 文件名使用 UUID，避免不同管理员上传同名文件时互相覆盖。

### 4.2 文档入库

入口：`POST /admin/rag/documents/{documentId}/ingest`

流程：

1. 校验文档存在。
2. 防止重复入库或入库中重复触发。
3. 将状态更新为入库中。
4. 使用 `ApachePoiDocumentParser` 解析 docx。
5. 使用 `DocumentSplitters.recursive(800, 100)` 切片。
6. 为每个切片补充 metadata：`documentId`、`fileName`、`chunkIndex`。
7. 分批调用 embedding 模型生成向量。
8. 使用稳定 point ID 写入 Qdrant：`documentId + chunkIndex` 生成 UUID。
9. 入库成功后更新状态、切片数量和向量数量。
10. 入库失败时记录失败状态和错误信息。

关键设计：

- 切片长度 800、重叠 100，兼顾上下文完整性和召回精度。
- embedding 分批大小为 10，避免超过部分兼容接口的批量限制。
- point ID 稳定生成，重试时同一文档同一切片会覆盖同一个向量，减少重复数据。

### 4.3 召回测试

入口：`POST /admin/rag/search-test`

流程：

1. 接收测试问题、最大召回数量、最低相似度。
2. 使用同一套 embedding 模型将问题向量化。
3. 直接调用 Qdrant HTTP 搜索接口。
4. 要求 Qdrant 返回 payload 和 score，不要求返回 vector。
5. 将 Qdrant 响应转换为 `RagSearchMatchVO`。

这样做的原因是：召回测试只需要知道“召回了什么”和“相关度是多少”，不需要在应用本地重新计算向量相似度。

## 5. AI 对话融合流程

### 5.1 原有对话链路

原有链路为：

```text
ChatConversationController
  -> ChatConversationServiceImpl
  -> AiChatGeneratorFacade
  -> AiChatGeneratorService
  -> 大模型流式输出
```

用户消息先写入数据库，AI 回复在流式输出完成后写入数据库。

### 5.2 接入后的链路

接入 RAG 后，正式聊天 Bean 在 `AiServices.builder(...)` 中挂载 `RetrievalAugmentor`：

```text
用户问题
  -> Qdrant 召回相关片段
  -> 注入为隐藏补充信息
  -> 大模型生成回答
  -> AI 回复流式返回
  -> AI 回复和 reference_docs 入库
```

会话标题生成 Bean 不接入 RAG，仍保持纯模型逻辑，避免标题生成被知识片段干扰。

### 5.3 隐藏补充信息策略

AI 对话中不向学生暴露 RAG 实现，因此系统提示词加入了“补充信息使用规则”：

- 只吸收与学生问题直接相关、能够支持回答的补充信息。
- 无关内容必须忽略。
- 常规考研英语问题即使没有补充信息，也应基于 AI 助教专业能力正常回答。
- 需要学生提供原文、题干、选项或作文内容时，用自然教学语言提示。
- 不提及 RAG、向量数据库、知识库、检索过程、上下文注入、参考资料列表等实现细节。

这个设计的核心是：**RAG 是后端增强能力，不是用户侧功能点**。

### 5.4 reference_docs 落库

因为 AI 对话是流式返回的，知识检索发生在模型调用前，而 AI 消息入库发生在流式输出完成后，所以新增了 `RagReferenceContext` 做临时桥接：

```text
检索阶段：RagReferenceContext.record(query, matches)
回复完成：RagReferenceContext.poll(userMessage)
消息入库：ChatMessageService.addChatMessage(..., referenceDocs)
```

这样可以做到：

- 不改 SSE 响应结构。
- 不改前端展示。
- 不影响用户消息入库。
- 只给 AI 回复消息补充 `reference_docs`。
- AI 回复失败时清理暂存引用，避免后续相同问题误用旧引用。

## 6. 前端实现说明

本次前端只新增管理员 RAG 管理页，不改 AI 对话页。

管理员页面功能包括：

- 文档上传。
- 文档列表。
- 入库操作。
- 召回测试。

AI 对话页没有展示引用来源，也没有 RAG 开关。原因是产品约束明确要求：用户不需要知道 RAG 的存在。

## 7. 编码过程中遇到的问题与解决方案

### 7.1 Qdrant 召回时报向量维度不一致

现象：

```text
java.lang.IllegalArgumentException:
Length of vector a (0) must be equal to the length of vector b (1024)
```

触发场景：

- AI 对话中最初使用 LangChain4j 的 `EmbeddingStoreContentRetriever` 进行检索。
- 当前 Qdrant 返回结果中某些 point 的 vector 为空。
- LangChain4j 适配器尝试在本地重新计算 cosine 分数时，拿到了 `0` 维向量和 `1024` 维查询向量，导致异常。

解决方案：

- 不再在 AI 对话中直接调用 LangChain4j 的 `EmbeddingStoreContentRetriever`。
- 复用 `RagDocumentServiceImpl.searchTest()` 中已经验证过的 Qdrant HTTP 搜索流程。
- 搜索时设置：

```json
{
  "with_payload": true,
  "with_vector": false
}
```

这样只使用 Qdrant 返回的 `score` 和 `payload`，不要求返回原始向量，也不在应用本地重新计算相似度。

最终效果：

- 召回测试和 AI 对话使用同一套稳定搜索逻辑。
- 避免 `0` 维向量与 `1024` 维向量比较异常。
- 如果检索异常，AI 对话会降级为原有模型对话能力，不影响用户继续使用。

### 7.2 RAG 信息不能暴露给学生

问题：

最初接入 RAG 时，容易把“参考资料”“知识库”“检索结果”等概念直接暴露给前端或模型回答，和产品约束冲突。

解决方案：

- 不在 AI 对话前端实现参考资料展示。
- 不修改 SSE 响应结构。
- 在系统提示词中明确要求不要提及 RAG、向量数据库、知识库、检索过程等实现细节。
- 将召回片段命名为“补充信息”，只作为模型内部辅助判断。
- 引用信息只写入数据库 `reference_docs`，用于后端追踪，不返回给学生。

### 7.3 AI 回复需要写入 reference_docs，但流式输出完成后才入库

问题：

RAG 检索发生在模型调用前，但 AI 回复内容是在流式输出完成后才统一入库。两个阶段之间需要传递本轮召回片段，否则无法给 AI 消息填充 `reference_docs`。

解决方案：

- 新增 `RagReferenceContext`。
- 检索阶段调用 `record(query, matches)` 暂存召回结果。
- 流式完成阶段调用 `poll(userMessage)` 取出引用 JSON。
- 新增 `ChatMessageService.addChatMessage(..., referenceDocs)` 重载方法。
- 原有 `addChatMessage(...)` 保持不变，避免影响已有用户消息和普通 AI 消息保存逻辑。

注意点：

- 只保存有文本内容的召回片段。
- 出错时清理暂存引用。
- 当前实现使用问题文本作为临时 key，并使用队列处理相同问题并发场景。后续如果要进一步增强，可将 conversationId 纳入 key。

### 7.4 无召回内容时不应机械回答“资料不足”

问题：

AI 助教本身具备考研英语通用辅导能力。如果每次没有召回到知识片段都回答“根据当前资料无法确定”，会让普通词汇、语法、写作句型等常规问题体验变差。

解决方案：

- 系统提示词区分“常规考研英语问题”和“必须依赖具体材料的问题”。
- 常规问题即使没有补充信息，也基于 AI 助教专业能力正常回答。
- 只有题目、原文、选项、段落、作文等材料缺失时，才自然提醒学生补充。
- 避免使用“当前资料不足”“知识库没有相关内容”等系统化表达。

## 8. 当前实现边界

当前版本已经支持第一版 RAG 融合，但仍有明确边界：

- 当前仅支持 docx 文档上传。
- 文档入库为手动触发，尚未做异步任务队列。
- 暂未支持按课程、班级、用户权限过滤知识片段。
- 暂未支持删除文档时同步删除 Qdrant point。
- 暂未做 rerank，仅使用 Qdrant 原始相似度排序。
- 暂未对召回片段做去重、相邻 chunk 合并或上下文扩展。
- `reference_docs` 已落库，但不在前端展示。

## 9. 后续优化方向

建议后续按优先级逐步增强：

1. 增加文档删除能力，并同步删除 Qdrant 中对应 point。
2. 给 RAG metadata 增加 `classroomId`、`courseId` 等字段，支持权限过滤。
3. 将入库流程改为异步任务，避免大文档处理阻塞 HTTP 请求。
4. 支持 PDF、Markdown、TXT 等更多文档格式。
5. 增加 rerank 或混合检索，提高召回准确率。
6. 对相邻 chunk 做合并，提升长段落回答质量。
7. 将 `RagReferenceContext` 的 key 从问题文本升级为 `conversationId + messageId/requestId`。
8. 增加 RAG 质量评估用例，沉淀常见问题和期望召回片段。

## 10. 验证记录

本次开发后执行过：

```bash
mvn -q -DskipTests compile
mvn -q -DskipTests test-compile
```

编译和测试编译均通过。

建议手工验证流程：

1. 管理员上传 docx 文档。
2. 在 RAG 管理页确认文档状态为已上传。
3. 点击入库，确认状态变为已入库，并显示切片数和向量数。
4. 使用召回测试输入与文档相关的问题，确认能返回相关片段。
5. 在 AI 助教页面提问同类问题，确认 AI 能自然吸收知识片段回答。
6. 查询 `chat_message` 表，确认对应 AI 消息的 `reference_docs` 字段已写入 JSON。
7. 确认前端 AI 对话页没有展示 RAG、知识库、参考资料等实现信息。
