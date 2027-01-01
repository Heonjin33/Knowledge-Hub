# AI 助教

负责助教的流式答疑和会话标题。答疑显式启用 RAG，标题调用同步模型入口。会话归属校验和会话 CRUD 由 `ChatConversationServiceImpl` 负责。

## 当前目录结构

```text
tutor/
├── TutorAssistant.java  # 选择提示词和 RAG 参数，调用 Harness，保存回答、引用与失败消息
├── TutorChatMemory.java  # 沿用 Redis 模型记忆和二十条消息窗口，转换历史消息角色
└── README.md  # 当前目录说明
```

助教的 RAG 引用来自同一轮生成结果，随回答写入 MySQL。Redis 模型记忆沿用 `chat-memory:` 键与已有消息格式，标题沿用历史的 `default` 记忆 ID。

[AI 应用层](../README.md)
