# AI Harness

共用模型执行入口。`AiHarness` 为同步调用和流式调用复用消息装配，按请求选择增强能力并调用模型适配器。应用层消费增量和完整结果，决定如何保存与响应。

## 当前目录结构

```text
harness/
├── adapter/  # 对接模型 SDK
│   └── langchain4j/  # 当前使用的 LangChain4j 模型配置和执行适配
├── api/  # 公共请求、消息、记忆和结果契约
└── capability/  # 由应用请求显式启用的能力
    └── rag/  # 检索增强的输入装配、接口与来源结构
```

维护时让模型执行、能力装配和业务提交保持各自的职责。同步与流式实现共享输入装配逻辑。

[适配器](adapter/README.md) · [公共契约](api/README.md) · [可选能力](capability/README.md) · [AI 模块](../README.md)
