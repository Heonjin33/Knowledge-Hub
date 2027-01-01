# 文章助手

针对当前 Markdown 文章回答读者的问题。应用每轮校验文章可读性，并把首轮正文快照、选区和问题交给 Harness。Harness 为完整正文和本轮输入预留容量，并按同一套预算规则选择历史问答。

## 当前目录结构

```text
article/
├── ArticleAssistantMemory.java  # 保存文章快照和已完成轮次，并适配统一记忆接口
├── ArticleAssistantService.java  # 校验请求、提供本轮文章材料、调用 Harness 或回放已有回答
└── README.md  # 当前目录说明
```

Redis 按用户、帖子和会话隔离，保留最近六轮完成问答，读取会话时续期一小时。按轮次 ID 重试时可回放已有回答。完整回答通过记忆接口原子提交，成功后 Controller 发出 `done`。

[AI 应用层](../README.md)
