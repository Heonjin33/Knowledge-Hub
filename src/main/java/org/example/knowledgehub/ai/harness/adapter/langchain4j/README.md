# LangChain4j 适配器

负责实际模型调用。适配器将项目的角色消息转换为 LangChain4j 请求，并把模型回调转成统一的流事件。

## 当前目录结构

```text
langchain4j/
├── ChatModelConfig.java  # 创建同步和流式模型的 prototype Bean，并绑定模型配置
├── LangChain4jExecutor.java  # 转换消息、执行模型、累计可见文本、读取本次用量并转发取消
└── README.md  # 当前目录说明
```

流式调用按顺序提供 `Delta` 和 `Completed`。收到上游取消句柄后，订阅取消可传递给模型。模型用量读取自当前响应。

[模型适配器](../README.md)
