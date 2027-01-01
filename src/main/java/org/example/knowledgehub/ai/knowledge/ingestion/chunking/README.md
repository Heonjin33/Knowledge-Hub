# 语义分块

将结构化文档转换成可入库的语义片段，尽量沿标题、章节和内容块边界拆分，并保留标题路径等检索所需信息。

## 当前目录结构

```text
chunking/
├── SemanticChunker.java  # 根据文档结构和 rag.chunker 配置生成 SemanticChunk
└── README.md  # 当前目录说明
```

[知识入库](../README.md)
