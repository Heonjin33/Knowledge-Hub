# AI 助教

负责助教的流式答疑和会话标题。答疑显式启用 RAG，标题调用同步模型入口。会话归属校验和会话 CRUD 由 `ChatConversationServiceImpl` 负责。

## 当前目录结构

```text
tutor/
├── TutorAssistant.java  # 选择提示词和 RAG 参数，调用 Harness，保存回答、引用与失败消息
└── README.md  # 当前目录说明
```

助教的 RAG 引用来自同一轮生成结果，随回答写入 MySQL。Harness 通过 Redis 记忆适配器读取最近二十条存储窗口内的消息，再按共享上下文规则裁剪。记忆沿用 `chat-memory:` 键与已有消息格式，标题沿用历史的 `default` 记忆 ID。

[AI 应用层](../README.md)
