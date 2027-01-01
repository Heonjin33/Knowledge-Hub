# 入库任务状态仓库

提供 Redis 中入库任务状态的保存、查询和删除能力。仓库按文档 ID 保存 JSON，使用 `rag:ingest:task:` 键前缀和二十四小时 TTL。

## 当前目录结构

```text
repository/
├── RagIngestTaskRepository.java  # 读写 Redis 任务状态并管理连接启动
└── README.md  # 当前目录说明
```

当前 `RagDocumentServiceImpl` 的入库主流程通过 MySQL 文档记录更新状态，尚未接入此 Redis 仓库。

[知识入库](../README.md)
