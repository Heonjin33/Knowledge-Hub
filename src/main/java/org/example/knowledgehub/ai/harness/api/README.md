# Harness 公共契约

定义应用与 Harness 之间交换的数据。应用传入本轮请求和可选会话记忆，通过统一事件读取增量和完整结果。

## 当前目录结构

```text
api/
├── AiContextOverflowException.java  # 本轮必需内容超过上下文容量的异常
├── AiConversationMemory.java  # 读取历史、按策略记录本轮输入并提交完整回答
├── AiMessage.java  # 角色与文本组成的统一消息结构
├── AiRequest.java  # 系统提示、本轮输入及可选 RAG、记忆和窗口覆盖值
├── AiResult.java  # 完整文本、单次用量和本轮召回来源
├── AiStreamEvent.java  # 可见文本增量 Delta 和成功完成事件 Completed
└── README.md  # 当前目录说明
```

通过 `AiConversationMemory` 提供对话历史。有会话记忆时，`Completed` 在完整回答提交给记忆后发出。应用再处理后续业务记录或 SSE 完成事件。

[AI Harness](../README.md)
