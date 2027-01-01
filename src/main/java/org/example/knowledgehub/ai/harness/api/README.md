# Harness 公共契约

定义应用与 Harness 之间交换的数据。应用传入请求、消息和可选会话记忆，通过统一事件读取增量和完整结果。

## 当前目录结构

```text
api/
├── AiConversationMemory.java  # 兼容需要在模型执行前读取和记录消息的业务记忆
├── AiMessage.java  # 角色与文本组成的统一消息结构
├── AiRequest.java  # 系统提示、历史、本轮输入及可选 RAG 和记忆
├── AiResult.java  # 完整文本、单次用量和本轮召回来源
├── AiStreamEvent.java  # 可见文本增量 Delta 和成功完成事件 Completed
└── README.md  # 当前目录说明
```

请求通过显式历史或会话记忆提供对话历史。`Completed` 表示模型执行成功，业务层随后完成持久化。

[AI Harness](../README.md)
