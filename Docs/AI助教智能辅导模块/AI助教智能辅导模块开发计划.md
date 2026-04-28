# AI 助教智能辅导模块 — 开发计划 & 接口设计文档

> **版本：** v1.0
> **作者：** AnHyeonjin
> **创建日期：** 2026-04-27
> **项目：** 知识库Hub（Knowledge-Hub）师生智能学习平台

---

## 一、项目概述

### 1.1 背景与目标

本项目「知学·师生智能学习平台」已完成用户认证与个人资料管理模块。现计划引入 **LangChain4j** 技术栈，构建 **AI 助教智能辅导模块**，为师生提供基于课程知识库的智能问答服务。

核心目标：
- 基于 LangChain4j 实现 AI 对话能力，支持多轮上下文对话
- 结合 RAG（检索增强生成）技术，让 AI 回答基于课程资料内容
- 为教师提供课程知识库管理能力（上传/管理课件）
- 为学生提供随时随地的 AI 答疑辅导体验

### 1.2 技术选型

| 层次 | 技术选型 | 说明 |
|------|----------|------|
| **LLM** | **DeepSeek**（`deepseek-chat`）或 **Qwen-Max**（通义千问） | 通过 LangChain4j `@AiService` 接入，支持中文教育场景 |
| **Embedding** | `bge-m3` 或 LangChain4j 内置 embedding | 中文语义向量化，用于 RAG 检索 |
| **向量数据库** | **Qdrant**（生产）/ **Chroma**（开发/快速原型） | 存储课程内容向量，支持相似度检索 |
| **Spring Boot 集成** | `langchain4j` + `langchain4j-spring-boot-starter` | 自动配置，开箱即用 |
| **文档解析** | LangChain4j `DocumentParser`（支持 PDF/HTML/Markdown） | 教师上传课件后自动解析入库 |
| **文本分块** | LangChain4j `TextSplitter` | 按语义将长文档切分为小块（chunk） |
| **对话历史存储** | Redis（已有） | 利用现有 Redis 存储多轮对话上下文 |

---

## 二、功能模块划分

本模块分为以下 4 个子模块：

| 子模块 | 描述 | 角色 |
|--------|------|------|
| **AI 对话（核心）** | 学生向 AI 助教提问，支持多轮上下文，支持 RAG | 学生/教师 |
| **知识库管理** | 教师上传课程资料（PDF/PPT/Markdown），AI 自动解析入库 | 教师/管理员 |
| **知识库检索** | 学生/教师检索已入库的知识条目 | 全部 |
| **会话管理** | 管理个人对话历史记录 | 全部 |

---

## 三、数据表设计

### 3.1 会话记录表（chat_conversation）

存储用户与 AI 之间的对话会话（一个会话包含多轮对话）。

```sql
CREATE TABLE chat_conversation (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '会话ID',
    user_id         BIGINT NOT NULL COMMENT '所属用户ID',
    title           VARCHAR(255) DEFAULT '新对话' COMMENT '会话标题（可AI生成摘要）',
    model           VARCHAR(64) DEFAULT 'deepseek-chat' COMMENT '使用的模型名称',
    status          TINYINT DEFAULT 1 COMMENT '状态：0-删除 1-正常',
    token_usage     INT DEFAULT 0 COMMENT '累计消耗token数',
    message_count   INT DEFAULT 0 COMMENT '累计消息数',
    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    is_delete       TINYINT DEFAULT 0,
    INDEX idx_user_id (user_id),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI会话记录表';
```

### 3.2 消息记录表（chat_message）

存储每条具体的消息（用户提问 / AI 回复）。

```sql
CREATE TABLE chat_message (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '消息ID',
    conversation_id BIGINT NOT NULL COMMENT '所属会话ID',
    role            VARCHAR(16) NOT NULL COMMENT '角色：user / assistant / system',
    content         TEXT NOT NULL COMMENT '消息内容',
    reference_docs  JSON COMMENT 'RAG引用文档列表（JSON数组）',
    token_count     INT DEFAULT 0 COMMENT '本条消息token数',
    latency_ms      INT DEFAULT 0 COMMENT '响应耗时（毫秒）',
    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_delete       TINYINT DEFAULT 0,
    INDEX idx_conversation_id (conversation_id),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI消息记录表';
```

### 3.3 知识库文档表（kb_document）

存储教师上传的课程资料元信息。

```sql
CREATE TABLE kb_document (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '文档ID',
    title           VARCHAR(255) NOT NULL COMMENT '文档标题',
    description     TEXT COMMENT '文档描述/简介',
    file_url        VARCHAR(512) COMMENT '原始文件COS地址',
    file_type       VARCHAR(32) COMMENT '文件类型：pdf / pptx / docx / markdown / html',
    file_size       BIGINT COMMENT '文件大小（字节）',
    course_id       BIGINT COMMENT '所属课程ID（预留）',
    uploaded_by     BIGINT NOT NULL COMMENT '上传人ID',
    chunk_count     INT DEFAULT 0 COMMENT '分块数量',
    status          TINYINT DEFAULT 0 COMMENT '状态：0-处理中 1-已入库 2-处理失败',
    is_delete       TINYINT DEFAULT 0,
    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_uploaded_by (uploaded_by),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档表';
```

### 3.4 知识块表（kb_chunk）

存储文档切片后的文本块及其向量。

```sql
CREATE TABLE kb_chunk (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '块ID',
    document_id     BIGINT NOT NULL COMMENT '所属文档ID',
    content         TEXT NOT NULL COMMENT '文本内容',
    chunk_index     INT NOT NULL COMMENT '在文档中的序号',
    metadata        JSON COMMENT '元信息：页码/章节/来源文件',
    token_count     INT DEFAULT 0 COMMENT 'token数量',
    create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
    is_delete       TINYINT DEFAULT 0,
    INDEX idx_document_id (document_id),
    INDEX idx_content_768 ((0)),        -- 向量字段（MySQL 8.0+ 可用 JSON / 或迁移至专用向量数据库）
    FULLTEXT INDEX ft_content (content) -- MySQL全文索引（备选检索）
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档块表';
```

> **说明：** 实际生产中，向量存储推荐使用 **Qdrant**，表 `kb_chunk` 中的向量字段可通过 JSON 存储 chunk ID，实际向量存于 Qdrant 集合中，通过 `document_id + chunk_index` 做关联映射。

---

## 四、API 接口设计

### 4.1 模块路由

所有 AI 相关接口统一挂载在 `/api/ai` 路径下：

```
/api/ai/
├── POST   /chat                           # 发送消息（核心对话）
├── GET    /chat/history/{conversationId}  # 获取会话历史
├── DELETE /chat/{conversationId}           # 删除会话
├── GET    /chat/list                      # 获取会话列表
│
├── GET    /kb/document/list              # 获取知识库文档列表
├── POST   /kb/document/upload             # 上传课程文档
├── DELETE /kb/document/{id}               # 删除知识库文档
├── GET    /kb/document/{id}               # 获取文档详情
├── POST   /kb/document/{id}/reindex       # 重新索引文档
│
├── GET    /kb/chunk/list                  # 搜索知识块（全文/向量检索）
└── GET    /kb/stats                       # 知识库统计信息
```

---

### 4.2 对话接口（Chat）

#### 4.2.1 发送消息 / 创建会话

```
POST /api/ai/chat
```

**请求头：**
```
Cookie: SESSION=<session_id>   // 已有登录态
```

**请求体：**

```json
{
    "conversationId": null,          // 可选。null表示新建会话；传入已有会话ID表示继续对话
    "message": "什么是机器学习？",    // 用户消息内容（必填）
    "model": "deepseek-chat",        // 可选。指定模型，默认使用配置
    "useRag": true,                  // 可选。是否启用RAG（检索增强），默认true
    "ragTopK": 5                     // 可选。RAG检索返回的Top-K条结果，默认5
}
```

**响应（成功）：**

```json
{
    "code": 0,
    "data": {
        "conversationId": 1,
        "messageId": 2,
        "answer": "机器学习是人工智能的一个分支，...",
        "references": [                // RAG引用来源
            {
                "chunkId": 101,
                "documentId": 5,
                "documentTitle": "人工智能导论 - 第3章",
                "content": "机器学习（Machine Learning，ML）是...",
                "score": 0.89
            },
            {
                "chunkId": 103,
                "documentId": 5,
                "documentTitle": "人工智能导论 - 第3章",
                "content": "监督学习是无监督学习之外的主要类别...",
                "score": 0.76
            }
        ],
        "tokenUsage": 3240,
        "latencyMs": 1250
    },
    "message": "ok"
}
```

**错误响应：**

```json
{
    "code": 50002,
    "data": null,
    "message": "AI服务暂时不可用，请稍后重试"
}
```

---

#### 4.2.2 获取会话历史

```
GET /api/ai/chat/history/{conversationId}
```

**路径参数：**
| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| conversationId | Long | 是 | 会话ID |

**查询参数：**

| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| pageNum | Integer | 否 | 1 | 页码 |
| pageSize | Integer | 否 | 20 | 每页条数（最大100） |

**响应（成功）：**

```json
{
    "code": 0,
    "data": {
        "conversationId": 1,
        "title": "关于机器学习的问题",
        "model": "deepseek-chat",
        "tokenUsage": 5820,
        "messageCount": 8,
        "messages": [
            {
                "id": 1,
                "role": "user",
                "content": "什么是机器学习？",
                "createTime": "2026-04-27T10:00:00"
            },
            {
                "id": 2,
                "role": "assistant",
                "content": "机器学习是人工智能的一个分支，...",
                "references": [...],
                "createTime": "2026-04-27T10:00:01"
            },
            {
                "id": 3,
                "role": "user",
                "content": "监督学习和无监督学习的区别是什么？",
                "createTime": "2026-04-27T10:01:00"
            },
            {
                "id": 4,
                "role": "assistant",
                "content": "监督学习与无监督学习的主要区别在于...",
                "references": [...],
                "createTime": "2026-04-27T10:01:02"
            }
        ]
    },
    "message": "ok"
}
```

---

#### 4.2.3 删除会话

```
DELETE /api/ai/chat/{conversationId}
```

**响应（成功）：**

```json
{
    "code": 0,
    "data": true,
    "message": "ok"
}
```

---

#### 4.2.4 获取会话列表

```
GET /api/ai/chat/list
```

**查询参数：**

| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| pageNum | Integer | 否 | 1 | 页码 |
| pageSize | Integer | 否 | 10 | 每页条数 |
| keyword | String | 否 | — | 按标题关键字搜索 |

**响应（成功）：**

```json
{
    "code": 0,
    "data": {
        "records": [
            {
                "conversationId": 1,
                "title": "关于机器学习的问题",
                "model": "deepseek-chat",
                "tokenUsage": 5820,
                "messageCount": 8,
                "lastMessageTime": "2026-04-27T10:05:00"
            }
        ],
        "total": 15,
        "pageNum": 1,
        "pageSize": 10
    },
    "message": "ok"
}
```

---

### 4.3 知识库接口（Knowledge Base）

#### 4.3.1 获取文档列表

```
GET /api/ai/kb/document/list
```

**查询参数：**

| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| pageNum | Integer | 否 | 1 | 页码 |
| pageSize | Integer | 否 | 10 | 每页条数 |
| status | Integer | 否 | — | 状态筛选：0-处理中 1-已入库 2-处理失败 |
| keyword | String | 否 | — | 按标题搜索 |

**响应（成功）：**

```json
{
    "code": 0,
    "data": {
        "records": [
            {
                "id": 1,
                "title": "人工智能导论 - 第3章",
                "description": "机器学习基础概念与算法",
                "fileType": "pdf",
                "fileSize": 2458624,
                "uploadedBy": 1001,
                "chunkCount": 45,
                "status": 1,
                "createTime": "2026-04-27T09:00:00"
            }
        ],
        "total": 8,
        "pageNum": 1,
        "pageSize": 10
    },
    "message": "ok"
}
```

---

#### 4.3.2 上传课程文档

```
POST /api/ai/kb/document/upload
Content-Type: multipart/form-data
```

**请求参数：**

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| file | File | 是 | 上传文件（支持 pdf / pptx / docx / markdown / html，最大 50MB） |
| title | String | 否 | 文档标题（默认使用文件名） |
| description | String | 否 | 文档描述 |

**响应（成功）：**

```json
{
    "code": 0,
    "data": {
        "documentId": 5,
        "title": "人工智能导论 - 第3章",
        "status": 0,
        "message": "文档已上传，正在后台处理中..."
    },
    "message": "ok"
}
```

**后端处理流程：**
1. 文件上传至腾讯 COS
2. 创建 `kb_document` 记录（status=0，处理中）
3. 异步任务：使用 LangChain4j `DocumentParser` 解析文档
4. `TextSplitter` 将文本切分为 chunk
5. `EmbeddingModel` 生成向量
6. 存入 Qdrant / Chroma 向量数据库
7. 更新 `kb_document.status = 1`（已入库）

---

#### 4.3.3 删除知识库文档

```
DELETE /api/ai/kb/document/{id}
```

**说明：** 删除文档时同步从向量数据库中移除对应 chunks。

**响应（成功）：**

```json
{
    "code": 0,
    "data": true,
    "message": "ok"
}
```

---

#### 4.3.4 搜索知识块

```
GET /api/ai/kb/chunk/search
```

**查询参数：**

| 参数 | 类型 | 必填 | 默认值 | 说明 |
|------|------|------|--------|------|
| query | String | 是 | — | 搜索关键词 |
| documentId | Long | 否 | — | 限定在某个文档内搜索 |
| topK | Integer | 否 | 5 | 返回Top-K结果（最大20） |

**响应（成功）：**

```json
{
    "code": 0,
    "data": {
        "query": "机器学习",
        "results": [
            {
                "chunkId": 101,
                "documentId": 5,
                "documentTitle": "人工智能导论 - 第3章",
                "content": "机器学习（Machine Learning，ML）是人工智能的核心技术之一...",
                "score": 0.89,
                "metadata": {
                    "page": 23,
                    "chapter": "第3章"
                }
            }
        ]
    },
    "message": "ok"
}
```

---

### 4.4 错误码扩展

在现有 `ErrorCode` 枚举中新增以下错误码：

```java
// AI 对话相关
CHAT_SERVICE_UNAVAILABLE(50030, "AI服务暂时不可用，请稍后重试"),
CHAT_CONVERSATION_NOT_FOUND(40430, "会话不存在或已删除"),
CHAT_MESSAGE_TOO_LONG(40030, "消息内容超出长度限制"),
CHAT_TOKEN_LIMIT_EXCEEDED(40031, "对话上下文超出Token上限，请开启新会话"),
CHAT_RATE_LIMIT_EXCEEDED(40032, "请求过于频繁，请稍后重试"),

// 知识库相关
KB_DOCUMENT_NOT_FOUND(40440, "文档不存在或已删除"),
KB_DOCUMENT_PROCESSING(50040, "文档正在处理中，请稍后刷新"),
KB_DOCUMENT_PROCESS_FAILED(50041, "文档处理失败，请重新上传"),
KB_FILE_TYPE_NOT_SUPPORTED(40040, "不支持的文件格式，请上传 pdf/pptx/docx/markdown/html"),
KB_FILE_SIZE_EXCEED(40041, "文件大小超出限制（最大50MB）"),
KB_EMPTY_CONTENT(40042, "文档内容为空，无法解析"),
KB_VECTOR_STORE_ERROR(50042, "向量存储服务异常");
```

---

## 五、核心实现方案

### 5.1 技术架构

```
┌─────────────────────────────────────────────────────────┐
│                    Vue 3 Frontend                        │
│           (Ant Design Vue 组件 + Pinia 状态管理)          │
└──────────────────────┬──────────────────────────────────┘
                       │ HTTP / SSE
┌──────────────────────▼──────────────────────────────────┐
│                  Spring Boot Backend                     │
│  ┌──────────────────────────────────────────────────┐  │
│  │           AiAssistantController                   │  │
│  │  ┌─────────────┐  ┌─────────────────────────┐   │  │
│  │  │ ChatController│  │ KnowledgeBaseController │   │  │
│  │  └──────┬───────┘  └──────────┬──────────────┘   │  │
│  └─────────┼──────────────────────┼──────────────────┘  │
│  ┌─────────▼──────────────────────▼──────────────────┐  │
│  │              AiAssistantService                    │  │
│  │  ┌─────────────┐  ┌─────────────────────────┐   │  │
│  │  │ ChatService  │  │  KnowledgeBaseService   │   │  │
│  │  └──────┬───────┘  └──────────┬──────────────┘   │  │
│  └─────────┼──────────────────────┼──────────────────┘  │
│  ┌─────────▼──────────────────────▼──────────────────┐  │
│  │              LangChain4j Core                      │  │
│  │  ┌─────────────────────────────────────────────┐  │  │
│  │  │  @AiService AiAssistant (chat + rag)        │  │  │
│  │  │  ┌─────────────┐  ┌─────────────────────┐   │  │  │
│  │  │  │ChatLanguage │  │   EmbeddingModel    │   │  │  │
│  │  │  │   Model     │  │  (bge-m3 / local)   │   │  │  │
│  │  │  └──────┬──────┘  └──────────┬──────────┘   │  │  │
│  │  │         │                    │              │  │  │
│  │  │         ▼                    ▼              │  │  │
│  │  │  ┌──────────────────────────────────────┐   │  │  │
│  │  │  │  AiService 实现（System Prompt +      │   │  │  │
│  │  │  │  ConversationContext + RAG Pipeline）  │   │  │  │
│  │  │  └──────────────────────────────────────┘   │  │  │
│  │  └─────────────────────────────────────────────┘  │  │
│  └──────────────────────────────────────────────────────┘  │
│  ┌──────────────┐              ┌──────────────────────┐     │
│  │   MySQL     │              │   Qdrant / Chroma     │     │
│  │ (会话/文档)  │              │    (向量数据库)       │     │
│  └──────────────┘              └──────────────────────┘     │
│  ┌──────────────┐              ┌──────────────────────┐     │
│  │    Redis     │              │   Tencent COS        │     │
│  │(对话历史缓存) │              │   (原始文件存储)       │     │
│  └──────────────┘              └──────────────────────┘     │
└──────────────────────────────────────────────────────────┘
```

### 5.2 关键实现类

```
src/main/java/org/example/knowledgehub/
├── controller/
│   ├── AiChatController.java          # AI对话接口
│   └── KnowledgeBaseController.java   # 知识库管理接口
├── service/
│   ├── AiChatService.java             # 对话服务接口
│   ├── AiChatServiceImpl.java         # 对话服务实现
│   ├── KnowledgeBaseService.java       # 知识库服务接口
│   └── KnowledgeBaseServiceImpl.java  # 知识库服务实现（文档解析 + 向量入库）
├── model/
│   ├── dto/ai/
│   │   ├── ChatRequest.java           # 对话请求DTO
│   │   └── ChatResponse.java          # 对话响应DTO
│   ├── entity/
│   │   ├── ChatConversation.java      # 会话实体
│   │   ├── ChatMessage.java           # 消息实体
│   │   ├── KbDocument.java            # 知识库文档实体
│   │   └── KbChunk.java               # 知识块实体
│   └── vo/ai/
│       ├── ChatHistoryVO.java         # 对话历史VO
│       └── KbDocumentVO.java          # 知识库文档VO
├── ai/                                # AI 核心模块
│   ├── AiAssistant.java               # LangChain4j @AiService 接口
│   ├── embedding/                     # Embedding 配置
│   │   └── EmbeddingModelConfig.java
│   ├── rag/                           # RAG 实现
│   │   ├── CourseKnowledgeRetriever.java
│   │   └── DocumentIngestionPipeline.java
│   └── config/
│       ├── LangChain4jConfig.java      # LangChain4j 自动配置
│       └── AsyncConfig.java           # 异步任务配置（文档解析）
├── mapper/
│   ├── ChatConversationMapper.java
│   ├── ChatMessageMapper.java
│   ├── KbDocumentMapper.java
│   └── KbChunkMapper.java
└── exception/
    └── ErrorCode.java                 # 新增 AI 相关错误码
```

### 5.3 LangChain4j AiService 定义（核心）

```java
@AiService
public interface AiAssistant {

    // 基础对话（不带 RAG）
    String chat(String userMessage);

    // RAG 增强对话（由 retriever 注入上下文）
    @UserMessage("{question}")
    @SystemMessage("""
        你是一位专业、耐心、富有教学经验的中文AI助教。
        请基于以下参考资料回答学生的问题。
        如果参考资料中没有相关信息，请如实告知学生，并尝试根据你的知识给出一般性回答。

        参考资料：
        {{式}}

        回答要求：
        1. 语言亲切友善，适合学生理解
        2. 如果涉及多个知识点，请分点说明
        3. 如有不确定的地方，明确指出
        4. 在回答结尾，可以适当引导学生深入思考或提供进一步学习的方向
        """)
    AiAnswer chatWithRag(@UserMessage String question, @MemoryId String sessionId);
}
```

### 5.4 System Prompt 设计

```java
public static final String TEACHING_ASSISTANT_SYSTEM_PROMPT = """
    # 角色设定
    你是「知学·AI助教」，一位专业、耐心、富有教学经验的中文在线助教。

    # 专业能力
    - 精通多学科知识，能深入浅出地讲解概念
    - 擅长启发式教学，通过提问引导学生自主思考
    - 能够根据学生的回答调整讲解深度和方式

    # 回答风格
    - 语言亲切友善，像一位耐心的学长/学姐
    - 善用比喻和实例，将抽象概念具体化
    - 适当使用emoji表情，让对话更生动（但不要过度）
    - 对于复杂问题，分步骤讲解，不一次性灌输大量信息

    # 限制
    - 只回答与学习相关的问题，对于无关问题礼貌引导
    - 不直接给出作业或考试的完整答案，而是提供解题思路
    - 如遇超出能力范围的问题，诚实说明，不编造信息
    - 严格基于提供的参考资料回答，若资料不足则明确说明

    # 平台信息
    - 平台名称：知学·师生智能学习平台
    - 当前用户：{{userName}}（{{userRole}}）
    - 会话ID：{{sessionId}}
    """;
```

---

## 六、开发计划（分阶段）

### 第一阶段：基础设施（预计 2-3 天）

| 序号 | 任务 | 交付物 |
|------|------|--------|
| 1 | 添加 Maven 依赖（langchain4j, qdrant-client, chromadb 等） | pom.xml |
| 2 | 新建数据库表（chat_conversation, chat_message, kb_document, kb_chunk） | SQL 脚本 |
| 3 | 新增 ErrorCode 枚举（AI 相关错误码） | ErrorCode.java |
| 4 | 创建实体类（Entity） | 4 个 JPA/MyBatis-Plus Entity |
| 5 | 创建 Mapper 接口 | 4 个 Mapper |
| 6 | 配置 LangChain4j（application.yml 配置项） | application.yml |

### 第二阶段：对话核心（预计 3-4 天）

| 序号 | 任务 | 交付物 |
|------|------|--------|
| 6 | 实现 AiChatService + AiChatServiceImpl | 核心对话逻辑 |
| 7 | 定义 LangChain4j @AiService 接口 | AiAssistant.java |
| 8 | 配置 ChatLanguageModel（DeepSeek / Qwen） | LangChain4jConfig.java |
| 9 | 实现对话历史存取（MySQL + Redis 缓存） | ChatMessageMapper + Redis |
| 10 | 实现 AiChatController（4 个接口） | REST API |

### 第三阶段：RAG 知识库（预计 4-5 天）

| 序号 | 任务 | 交付物 |
|------|------|--------|
| 11 | 配置 EmbeddingModel（bge-m3 本地 或 OpenAI embedding） | EmbeddingModelConfig |
| 12 | 实现 DocumentParser（支持 PDF/PPTX/DOCX/Markdown） | 文档解析器 |
| 13 | 实现 TextSplitter（语义分块策略） | 文本分块器 |
| 14 | 配置 Qdrant / Chroma 向量数据库 | VectorStoreConfig |
| 15 | 实现 KnowledgeBaseServiceImpl（上传 → 解析 → 入库） | 知识库服务 |
| 16 | 实现检索增强（Retrieval）并接入对话流 | RAG Pipeline |
| 17 | 实现 KnowledgeBaseController（文档管理 + 搜索接口） | REST API |

### 第四阶段：前端集成（预计 3-4 天）

| 序号 | 任务 | 交付物 |
|------|------|--------|
| 18 | 新建前端页面：`/ai-chat`（AI 助教对话页面） | Vue 组件 |
| 19 | 实现 SSE 流式响应（后端 → 前端实时打字效果） | StreamingResponse |
| 20 | 实现会话列表侧边栏 | 会话管理 UI |
| 21 | 实现知识库管理页面（教师上传/管理文档） | 知识库管理 UI |
| 22 | 接入 Pinia store（aiStore） | 状态管理 |

### 第五阶段：优化与测试（预计 2-3 天）

| 序号 | 任务 | 交付物 |
|------|------|--------|
| 23 | 对话历史分页加载优化 | 分页查询 |
| 24 | 前端 SSE 流式输出体验优化 | 前端打字效果 |
| 25 | Token 用量统计与展示 | 用量监控 |
| 26 | 敏感词过滤与内容安全 | Content Moderation |
| 27 | 单元测试（Service 层） | JUnit 测试用例 |
| 28 | 接口文档完善（Knife4j） | 在线 API 文档 |

---

**总预计工时：约 14-19 个工作日**

---

## 七、配置项说明（application.yml 扩展）

```yaml
# LangChain4j 配置
langchain4j:
  # LLM 配置
  model-provider: deepseek          # 或 qwen / ollama
  deepseek:
    api-key: ${DEEPSEEK_API_KEY}
    base-url: https://api.deepseek.com
    model-name: deepseek-chat
    temperature: 0.7
    max-tokens: 2048

  # Embedding 配置
  embedding:
    provider: local                 # 或 openai / zhipuai
    model-name: BAAI/bge-m3         # HuggingFace 模型名（local 模式）
    dimension: 1024

  # RAG / 向量数据库配置
  rag:
    top-k: 5                        # 检索返回 Top-K 条
    min-score: 0.6                  # 最小相似度阈值
    max-chunks: 10                  # 单次最多注入的 chunks

  # 对话配置
  chat:
    max-history-messages: 20        # 最多保留历史消息轮数
    max-token-per-message: 2000     # 单条消息最大 token

# 知识库配置
knowledge-base:
  upload:
    max-file-size: 52428800         # 50MB
    allowed-types:
      - pdf
      - pptx
      - docx
      - markdown
      - html
    storage-path: cos://knowledge-hub/kb/documents/
  chunk:
    max-chunk-size: 500             # 每块最大字符数
    overlap: 50                      # 块间重叠字符数
```

---

## 八、前端页面规划

### 8.1 AI 助教对话页面 (`/ai-chat`)

**布局：**
```
┌─────────────────────────────────────────────────────────────┐
│  [Logo]  知学·AI助教          [知识库] [设置] [我的]          │
├────────────┬────────────────────────────────────────────────┤
│            │                                                │
│  会话列表   │            对话区域（消息列表）                  │
│  ─────────  │  ┌────────────────────────────────────────┐   │
│  + 新对话   │  │  🤖 AI助教                              │   │
│  ─────────  │  │  欢迎使用知学AI助教！有什么学习上的问题    │   │
│  📄 会话1   │  │  可以随时问我哦～                        │   │
│  📄 会话2   │  └────────────────────────────────────────┘   │
│  📄 会话3   │                                                │
│  ...       │  ┌────────────────────────────────────────┐    │
│            │  │  👤 用户                               │    │
│            │  │  什么是机器学习？                        │    │
│            │  └────────────────────────────────────────┘    │
│            │                                                │
│            ├────────────────────────────────────────────────┤
│            │  [输入框: 请输入您的问题...]        [发送] [📎] │
└────────────┴────────────────────────────────────────────────┘
```

**功能特性：**
- SSE 流式输出（打字机效果）
- 会话列表（创建/切换/删除）
- RAG 引用来源展示（可点击展开原文）
- 输入框支持 Enter 发送，Shift+Enter 换行
- 附件按钮（支持上传图片/文档供 AI 分析）

### 8.2 知识库管理页面 (`/ai-chat/knowledge`)

**布局（教师视图）：**
```
┌─────────────────────────────────────────────────────────────┐
│  知识库管理                              [上传文档]           │
├─────────────────────────────────────────────────────────────┤
│  [搜索框]                              [状态筛选 ▼]         │
├─────────────────────────────────────────────────────────────┤
│  ┌──────────────────────────────────────────────────────┐   │
│  │ 📄 人工智能导论 - 第3章.pdf          [已入库] [删除]    │   │
│  │     机器学习基础概念与算法 · 45个知识块 · 2.3MB        │   │
│  │     上传于 2026-04-27 09:00  [重新索引]              │   │
│  └──────────────────────────────────────────────────────┘   │
│  ┌──────────────────────────────────────────────────────┐   │
│  │ 📄 数据库系统概论 - 第5章.pptx        [处理中...]       │   │
│  │     关系型数据库基础 · — 个知识块 · 5.1MB              │   │
│  └──────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────┘
```

---

## 九、注意事项与风险

| 风险项 | 描述 | 应对方案 |
|--------|------|----------|
| **API 成本** | LLM 调用按 token 收费，需控制调用频率 | 实现 token 用量统计 + 缓存对话历史减少重复调用 |
| **响应延迟** | LLM 生成 + RAG 检索可能有延迟 | 前端 SSE 流式输出，后端异步处理文档解析 |
| **向量数据库选型** | Qdrant 需要额外部署，Chroma 轻量但不适合生产 | 开发阶段用 Chroma（内存），生产迁移 Qdrant |
| **内容安全** | 学生可能提问不当内容 | 配置 System Prompt 限制范围 + 敏感词过滤 |
| **大文件解析** | PDF/PPTX 解析耗时较长 | 异步处理 + 进度轮询接口 |
| **Token 上限** | 多轮对话历史过长会超出 LLM 的 context 窗口 | 自动截断/摘要旧消息，限制最大历史轮数 |

---

## 十、参考文档

- [LangChain4j 官方文档](https://docs.langchain4j.dev/)
- [LangChain4j Spring Boot Starter](https://docs.langchain4j.dev/tutorials/spring-boot-integration)
- [LangChain4j RAG Guide](https://docs.langchain4j.dev/tutorials/rag)
- [Qdrant 官方文档](https://qdrant.tech/documentation/)
- [DeepSeek API 文档](https://platform.deepseek.com/docs)
- [BGE-M3 Embedding 模型](https://huggingface.co/BAAI/bge-m3)
