# Harness 可选能力

集中维护能增强模型请求的共用能力。应用通过请求选项决定启用什么，能力实现只处理本轮上下文及其结果。

## 当前目录结构

```text
capability/
└── rag/  # 检索增强的输入装配、接口与来源结构
```

目前由 Harness 装配的能力是 RAG。具体知识库实现位于 `ai/knowledge/search/`，由需要检索的应用选择。

[RAG 能力](rag/README.md) · [AI Harness](../README.md)
