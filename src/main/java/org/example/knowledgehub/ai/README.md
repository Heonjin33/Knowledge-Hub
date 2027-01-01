# AI 模块

这里包含 AI 场景、共享模型执行基座和知识库实现。应用层选择上下文与能力，Harness 执行模型请求，知识库提供入库和检索。HTTP、SSE 协议以及会话和文章的权限规则由各业务入口负责。

## 当前目录结构

```text
ai/
├── application/  # 助教和文章助手的业务流程
│   ├── article/  # 文章问答、正文快照和轮次提交
│   └── tutor/  # 助教答疑、标题生成和聊天记录
├── harness/  # 共用的模型执行、能力装配和 SDK 适配
│   ├── adapter/  # 对接模型 SDK
│   │   └── langchain4j/  # 当前使用的 LangChain4j 模型配置和执行适配
│   ├── api/  # 公共请求、消息、记忆和结果契约
│   └── capability/  # 由应用请求显式启用的能力
│       └── rag/  # 检索增强的输入装配、接口与来源结构
├── knowledge/  # 知识库配置、文档入库和实际检索
│   ├── ingestion/  # 文档解析、语义分块、模型标注及任务状态仓库
│   │   ├── annotation/  # 通过 Harness 生成片段元数据
│   │   ├── chunking/  # 根据文档结构生成语义片段
│   │   ├── model/  # 文档、内容块、片段与元数据模型
│   │   ├── parser/  # DOCX 解析与表格转换
│   │   └── repository/  # Redis 入库任务状态仓库
│   └── search/  # 现有 Qdrant HTTP 知识召回实现
└── tools/  # 已有的本地业务工具草稿
```

从场景行为开始排查时，先看应用层。从模型请求、流事件或能力装配开始排查时，先看 Harness。

[应用场景](application/README.md) · [AI Harness](harness/README.md) · [知识库](knowledge/README.md) · [本地工具](tools/README.md) · [AI Harness 维护指南](../../../../../../../Docs/AI%20Harness模块/AI%20Harness%20维护指南.md)
