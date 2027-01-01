# RAG 能力

根据应用传入的 `RagOptions` 查询知识，把适用的召回片段加入模型输入，并返回同一轮的结构化来源。

## 当前目录结构

```text
rag/
├── KnowledgeRetriever.java  # 知识检索接口，接受查询文本、最多候选数和最低分数
├── RagCapability.java  # 执行召回、过滤空文本、渲染增强输入并处理降级
├── RagOptions.java  # 场景选择的检索器、阈值、模板和空召回提示
├── RagSource.java  # 候选片段的文本、分数和来源标识
└── README.md  # 当前目录说明
```

检索成功但无命中时，可按应用配置注入兜底提示。检索异常时沿用原问题。`RagSource` 随本轮结果传递，引用的持久化由应用负责。

[Harness 可选能力](../README.md)
