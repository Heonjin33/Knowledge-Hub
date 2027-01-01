# AI 应用层

把业务数据组装为 Harness 请求，并在模型完成后按场景回写结果。权限检查、会话策略、提示词选择和能力启用都在业务侧决定。

## 当前目录结构

```text
application/
├── article/  # 文章问答、正文快照和轮次提交
└── tutor/  # 助教答疑、标题生成和聊天记录
```

助教与文章助手的提示词存放在 `src/main/resources/prompt/` 的 `tutor/` 和 `article/` 目录。

[文章助手](article/README.md) · [AI 助教](tutor/README.md) · [AI 模块](../README.md)
