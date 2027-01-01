# 知识检索

为管理端召回试查和助教 RAG 提供同一套检索实现。先将查询文本向量化，再向 Qdrant 查询候选片段，按返回顺序还原分数、正文与来源信息。

## 当前目录结构

```text
search/
├── QdrantKnowledgeRetriever.java  # 通过 HTTP Query API 读取候选分数和载荷，返回 RagSource
└── README.md  # 当前目录说明
```

查询开启 `with_payload`，关闭 `with_vector`，直接使用 Qdrant 返回的分数。管理端在业务服务中映射响应字段，助教由 Harness 将合适的片段加入模型输入。

[知识库](../README.md)
