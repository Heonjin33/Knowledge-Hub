# 知识库

维护考研英语知识库的配置、入库处理和向量召回。管理端召回试查和助教答疑共用搜索实现，文档管理流程由 `RagDocumentServiceImpl` 编排。

## 当前目录结构

```text
knowledge/
├── ingestion/  # 文档解析、语义分块、模型标注及任务状态仓库
│   ├── annotation/  # 通过 Harness 生成片段元数据
│   ├── chunking/  # 根据文档结构生成语义片段
│   ├── model/  # 文档、内容块、片段与元数据模型
│   ├── parser/  # DOCX 解析与表格转换
│   └── repository/  # Redis 入库任务状态仓库
└── search/  # 现有 Qdrant HTTP 知识召回实现
```

知识库负责提供可检索的片段。Harness 的 RAG 能力决定怎样根据本轮请求调用检索并注入上下文。

[知识入库](ingestion/README.md) · [知识检索](search/README.md) · [AI 模块](../README.md)
