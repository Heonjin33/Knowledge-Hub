# 片段元数据标注

通过 `AiHarness.complete()` 为语义片段生成摘要、关键词、主题和意图等元数据。业务代码解析模型响应并在调用失败时生成降级元数据。

## 当前目录结构

```text
annotation/
├── ChunkMetadataAnnotator.java  # 组织标注提示、解析响应、填充元数据并兼容模型失败
└── README.md  # 当前目录说明
```

调用成功时会将摘要和关键词作为前缀加入片段正文，供后续检索使用。

[知识入库](../README.md)
