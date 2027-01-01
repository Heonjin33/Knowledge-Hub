# 知识入库

提供知识文档入库使用的组件。当前流程由 `RagDocumentServiceImpl` 编排，将 DOCX 解析为结构化内容，按语义分块并标注，然后生成向量写入 Qdrant。

## 当前目录结构

```text
ingestion/
├── annotation/  # 通过 Harness 生成片段元数据
├── chunking/  # 根据文档结构生成语义片段
├── model/  # 文档、内容块、片段与元数据模型
├── parser/  # DOCX 解析与表格转换
└── repository/  # Redis 入库任务状态仓库
```

[元数据标注](annotation/README.md) · [语义分块](chunking/README.md) · [数据模型](model/README.md) · [文档解析](parser/README.md) · [任务状态仓库](repository/README.md) · [知识库](../README.md)
