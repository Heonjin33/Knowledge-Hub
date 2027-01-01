# RAG 知识入库进阶

> 日期：2026-05-11
> 模块：AI 助教智能辅导模块
> 范围：语义分块、LLM 元数据标注、DOCX 结构化解析等入库流水线核心组件

## 1. 概述

本次进阶开发在已完成的 RAG 基础入库能力之上，引入了三个关键增强：

1. **学术文档结构化解析**（`AcademicDocumentParser`）— 解析 DOCX 时识别标题层级、表格和列表，保留文档原始语义结构。
2. **语义边界分块**（`SemanticChunker`）— 以「标题段落」为语义边界切割文档，使每个 chunk 主题独立、上下文完整。
3. **LLM 元数据标注**（`ChunkMetadataAnnotator`）— 将每个 chunk 送入大模型，提取摘要、关键词、主题和意图标签，丰富入库元数据。

这三个组件构成一条完整的语义入库流水线：

```
DOCX 文件
    │
    ▼
AcademicDocumentParser
    │  解析标题层级、内容块（段落/表格/列表）
    ▼
StructuredDocument
    │
    ▼
SemanticChunker
    │  以标题为语义边界分块
    ▼
List<SemanticChunk>
    │
    ▼
ChunkMetadataAnnotator
    │  LLM 生成摘要/关键词/主题/意图
    ▼
List<SemanticChunk>（含元数据）
    │
    ▼
Embedding → Qdrant
```

## 2. 学术文档结构化解析

### 2.1 核心组件

- `AcademicDocumentParser` — 主解析器，`@Component`，注入 `MarkdownTableConverter`。
- `MarkdownTableConverter` — DOCX 表格转 Markdown 字符串。

### 2.2 标题识别策略

解析器面临的最大挑战是用户上传的 DOCX 文档不一定使用了规范的 Word 样式（Heading1/2/3…）。因此采用双轨识别：

| 轨道 | 条件 | 处理方式 |
|------|------|----------|
| 样式轨 | `paragraph.getStyle()` 非空 | 匹配 `Heading`、`Title`、`H[1-6]` 等关键字 |
| 正则轨 | 样式缺失 | 匹配中文序号（一、二、三…）、阿拉伯数字序号（1. 2.）、章节关键字（Chapter/Section/第/章） |

正则轨确保即使文档未使用 Word 内置样式，只要标题包含序号前缀就能正确识别。

### 2.3 层级推断

- 章节级中文序号（一、二、三…）→ level = 1
- 二级阿拉伯序号（1. 2. 或 1、2、）→ level = 2
- 其余识别到的标题默认 level = 3

层级切换时，解析器会提交当前 section 再开启新 section，保证层级递进正确。

### 2.4 内容块类型

解析后的内容抽象为五种 `ContentBlock` 类型：

| 类型 | 说明 | 存储格式 |
|------|------|----------|
| `paragraph` | 普通段落 | 原始文本 |
| `heading` | 标题 | 原始文本 + level |
| `table` | 表格 | 转为 Markdown 格式字符串 |
| `list` | 列表 | bullet 点连接的单字符串 |
| `image` | 图片 | alt 文本占位 |

表格转 Markdown 逻辑：遍历每一行，用 `|` 分隔单元格内容；在表头行之后插入 Markdown 分隔行 `|---|`；单元格内换行符替换为空格以适应单行格式。

### 2.5 核心文件

```
src/main/java/org/example/knowledgehub/ai/rag/parser/
├── AcademicDocumentParser.java    # 主解析器
└── MarkdownTableConverter.java    # 表格转换器
```

## 3. 语义边界分块

### 3.1 分块策略设计理念

传统固定长度分块（如 LangChain4j 的 `RecursiveCharacterTextSplitter`）将文档切为均匀碎片，割裂语义完整性。本次采用**语义边界分块**，以标题段落作为天然语义分界点——每个标题通常标识一个独立主题或子主题。

### 3.2 配置参数

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `minChunkSize` | 100 | chunk 最少字符数，低于此值丢弃 |
| `targetChunkSize` | 800 | 建议大小，达到此值开始考虑切割 |
| `maxChunkSize` | 1500 | 硬上限，任何 chunk 不会超过此值 |
| `subheadingBonus` | 200 | 含子标题时允许额外超出 max 的配额 |

配置路径：`application.yml` 中 `rag.chunker.*`。

### 3.3 分块流程

遍历文档 sections 中的每一个 block：

1. **标题块**（`TYPE_HEADING`）：先判断当前累积内容是否达到最小长度，若达到则提交一个 chunk；随后以此标题开启新的累积区，并标记 `hasSubheading = true`。

2. **表格块**（`TYPE_TABLE`）：优先与当前累积内容拼接（不跨越语义边界），若拼接后超出硬上限则先提交当前 chunk，再单独开始新 chunk。

3. **普通段落块**：追加到当前累积区。当累积长度超过 `targetChunkSize` 时，按以下优先级切割：
   - 优先找最后一个完整句子结束符（中文：。！？；英文：.!?）作为断点；
   - 若找不到可用句子边界，降级为按空格断词；
   - 若仍无法切割，直接在 `targetChunkSize` 处强制截断。

4. **超长段落**（> `maxChunkSize`）：退化为按句子逐个拼接，每凑满 `maxChunkSize` 提交一个 chunk，剩余不足一个 chunk 的内容与下一个段落合并。

### 3.4 子标题 bonus 机制

当 chunk 内存在子标题标记时，其有效硬上限扩大为 `maxChunkSize + subheadingBonus`（200字符）。这保证了「子标题 + 紧随其下的正文」不会被强制拆分，因为它们天然属于同一个语义单元。

### 3.5 chunk 属性

每个 `SemanticChunk` 包含：

- `chunkId` — 随机 UUID
- `content` — chunk 正文内容
- `headingPath` — 标题路径，形如 "第一章 写作基础 > 第一节 开头句型"
- `sectionLevel` — 当前 section 的层级
- `parentTitle` — 直属父标题文本
- `metadata` — LLM 标注的元数据（入库前为 null）

## 4. LLM 元数据标注

### 4.1 标注目标

将每个 `SemanticChunk` 送入大模型（DeepSeek），提取四维元数据：

| 字段 | 说明 | 示例 |
|------|------|------|
| `summary` | 不超过 100 字的片段摘要 | "本文介绍了考研英语写作中常用的开头句型和经典模板" |
| `keywords` | 3-5 个核心关键词 | "考研英语, 写作开头, 模板句型, 传统文化" |
| `topic` | 所属学科主题 | "写作" |
| `intent` | 语义意图类型 | "explanation" |

意图类型候选集：`definition`（概念定义）、`example`（例子案例）、`explanation`（原理说明）、`procedure`（操作步骤）、`comparison`（对比比较）、`general`（一般性内容）。

### 4.2 标注 Prompt 设计

Prompt 包含三部分约束：

1. **格式约束** — 要求严格返回 JSON（可选 markdown 包裹），避免模型输出过多解释性文字。
2. **内容约束** — summary 限制字数、keywords 限制数量范围、topic 从固定枚举选择。
3. **领域约束** — topic 限定为考研英语领域（词汇、语法、写作、阅读、翻译、完形填空、应试技巧、综合）。

### 4.3 批量标注与限流

标注以批量方式进行，默认每批 3 条。批次之间休息 300ms，避免触发 LLM API 的速率限制。

### 4.4 内容注入

标注完成后，将「摘要」和「关键词」以结构化前缀形式注入 chunk 正文：

```
【摘要】本文介绍了考研英语写作中常用的开头句型...
【关键词】考研英语, 写作开头, 模板句型
<原始正文内容>
```

这样做的好处是：检索命中的文本自带上下文提示，下游 AI 模型在读取 chunk 时无需额外工具调用即可了解片段主题。

### 4.5 降级策略

若 LLM 调用失败（网络异常、模型响应格式错误等），自动降级为启发式标注：

- `summary` → 固定值"内容片段"
- `keywords` → 取内容前三个词（按空白和标点分割）
- `topic` → 基于关键词模式匹配推断（如含"algorithm"推断为"algorithms"）
- `intent` → `"general"`

降级保证了流水线始终有元数据可用，不会因单点故障中断整条入库链路。

### 4.6 核心文件

```
src/main/java/org/example/knowledgehub/ai/rag/annotation/
└── ChunkMetadataAnnotator.java   # LLM 元数据标注器
```

## 5. 完整入库流水线集成

### 5.1 服务层接入

在 `RagDocumentServiceImpl.ingestDocument()` 中，四步串联：

```text
Step 1: academicDocumentParser.parseDocx(filePath)
        → StructuredDocument

Step 2: semanticChunker.chunk(structuredDoc)
        → List<SemanticChunk>（无元数据）

Step 3: chunkMetadataAnnotator.annotate(rawChunks)
        → List<SemanticChunk>（含元数据 + 注入内容）

Step 4: enrichSegments(annotatedChunks, document)
        → List<TextSegment>（LangChain4j 格式，含完整 metadata）
        → embeddingModel.embedAll(...)
        → embeddingStore.addAll(...)
```

### 5.2 metadata 字段传递

`enrichSegments` 将 chunk 的结构化元数据和 LLM 标注信息合并注入 `TextSegment.metadata`：

- 基础信息：`documentId`、`fileName`、`chunkIndex`、`chunkId`
- 语义信息：`headingPath`、`parentTitle`、`sectionLevel`
- LLM 标注：`topic`、`intent`、`difficulty`

这些 metadata 最终写入 Qdrant payload，支持按 topic/intent 做过滤检索。

### 5.3 稳定 Point ID

Qdrant point ID 由 `documentId + chunkIndex` 生成 UUID，同一文档同一切片重复入库会覆盖已有向量，避免重复数据积累。

## 6. 测试策略

### 6.1 集成测试

`SemanticIngestionPipelineTest` 按顺序执行四个测试阶段：

| Phase | 测试内容 | 是否调用 LLM |
|-------|----------|-------------|
| 1 | `AcademicDocumentParser` 解析真实 DOCX | 否 |
| 2 | `SemanticChunker` 分块质量验证 | 否 |
| 3 | `ChunkMetadataAnnotator` LLM 标注（取前2条） | 是 |
| 4 | 端到端流水线 + TXT 报告输出（取全部 chunk） | 是 |

Phase 3 和 4 调用真实 LLM，会产生 API 费用。测试文件默认只取前 2 条标注，避免全量文档标注产生过多费用。

### 6.2 报告输出

端到端测试将每个 chunk 的元数据和正文写入：

```
src/test/resources/rag/output/rag_chunks_{yyyyMMdd_HHmmss}.txt
```

报告格式：

```
================================================================================
Chunk #1 / N
--------------------------------------------------------------------------------
【Chunk ID】    a1b2c3d4-...
【Heading Path】 第一章 写作基础 > 第一节 开头句型
【Topic】       写作
【Intent】      explanation
【Keywords】    考研英语, 开头句型, 模板
【Summary】
   本文介绍考研英语写作中常用的开头句型...
【正文内容】
【摘要】...
【关键词】...
<原始正文内容>
================================================================================
```

供人工审查分块质量和标注效果。

## 7. 与基础版的差异对比

| 维度 | 基础版（RAG 知识库与 AI 对话融合开发沉淀） | 本次进阶版 |
|------|-----------------------------------------|-----------|
| 文档解析 | ApachePoiDocumentParser（纯文本提取） | AcademicDocumentParser（保留标题层级） |
| 分块策略 | RecursiveCharacterTextSplitter(800, 100) | 语义边界分块（标题作为语义断点） |
| 元数据 | 仅 documentId、fileName、chunkIndex | 追加 LLM 生成的 summary、keywords、topic、intent |
| 内容注入 | 无 | 【摘要】【关键词】注入正文 |
| 模型依赖 | 仅 embedding 模型 | embedding + LLM（DeepSeek） |

## 8. 当前实现边界

- 当前仅支持 docx 文档格式。
- LLM 标注 prompt 的 topic 枚举限定为考研英语领域，如需扩展到其他学科需修改 prompt 模板。
- 降级策略的 topic 检测为简单关键词匹配，无法处理歧义。
- 入库流程为同步执行，大文档（百页以上）可能耗时较长，建议后续改造为异步任务。

## 9. 后续优化方向

1. **异步入库**：大文档入库改造为异步任务，支持状态轮询和进度推送。
2. **多格式支持**：扩展 PDF、Markdown、TXT 等格式解析器。
3. **topic 领域化**：支持配置化扩展 topic 枚举和意图类型，不硬编码在 prompt 中。
4. **标注增强**：在 summary 中要求模型识别 chunk 在原文中承接的上一个 chunk 主题，用于相邻 chunk 合并。
5. **质量评估**：沉淀一批标准测试问答对，评估入库后的召回准确率和标注质量。
