# 模型适配器

集中管理 Harness 与模型 SDK 之间的转换，将项目内部的角色消息和结果映射到外部接口，并隔离模型配置与回调细节。

## 当前目录结构

```text
adapter/
└── langchain4j/  # 当前使用的 LangChain4j 模型配置和执行适配
```

[LangChain4j 适配器](langchain4j/README.md) · [AI Harness](../README.md)
