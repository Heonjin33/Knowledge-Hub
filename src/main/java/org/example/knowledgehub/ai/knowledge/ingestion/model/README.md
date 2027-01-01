# 入库数据模型

定义从文档解析到语义分块、元数据标注之间传递的业务对象。

## 当前目录结构

```text
model/
├── ChunkMetadata.java  # 摘要、关键词、主题、意图和难度等标注字段
├── ContentBlock.java  # 段落、标题、表格、列表和图片等文档内容块
├── DocumentSection.java  # 分组保存章节标题、层级和内容块
├── MediaAsset.java  # 记录媒体资源的类型、文件名、替代文本和可选数据
├── SemanticChunk.java  # 待标注和向量化的语义片段及其结构信息
├── StructuredDocument.java  # 解析后的文档结构、章节和媒体资源
└── README.md  # 当前目录说明
```

[知识入库](../README.md)
