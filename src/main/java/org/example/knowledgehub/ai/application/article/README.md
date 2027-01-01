# 文章助手

针对当前 Markdown 文章回答读者的问题。应用每轮校验文章可读性，使用首轮正文快照，优先保留正文和当前选区，再按输入预算选择历史问答。

## 当前目录结构

```text
article/
├── ArticleAssistantMemory.java  # 保存文章快照、已完成轮次和 Redis 比较更新
├── ArticleAssistantService.java  # 校验请求、组装上下文、调用 Harness、回放或提交整轮
└── README.md  # 当前目录说明
```

Redis 按用户、帖子和会话隔离，保留最近六轮完成问答，读取会话时续期一小时。按轮次 ID 重试时可回放已有回答。应用在完整回答提交后结束流，Controller 随后发出 `done`。

[AI 应用层](../README.md)
