# 知学 · 师生智能学习平台

知学是一个面向师生协作学习场景的智能学习平台，围绕用户账号、班级空间、AI 助教和 RAG 知识库构建。平台支持教师创建班级、学生加入学习空间、用户维护个人资料，并通过 AI 助教提供考研英语专项辅导。管理员可以维护 RAG 知识库，将课程资料写入向量数据库，让 AI 助教在后端自动结合知识片段进行回答。

## 功能总览

- 用户账号：账号注册、账号密码登录、邮箱验证码登录、找回密码、修改密码、个人资料维护、头像上传。
- 班级空间：教师创建班级、编辑班级、启停班级、删除班级、学生通过班级码加入、退出班级、学生列表管理、成员备注、助教身份设置。
- AI 助教：多轮会话、会话列表、会话重命名、会话删除、历史消息分页、SSE 流式回答、Redis 对话记忆、AI 自动生成会话标题。
- RAG 知识库：管理员上传 docx 文档、文档列表、文档入库、Qdrant 向量存储、召回测试、AI 对话隐藏增强、AI 回复引用信息落库。
- 权限控制：普通用户、教师、管理员角色区分；RAG 管理入口仅管理员可见。

## 界面截图

### 登录与账号入口

支持账号密码登录、邮箱验证码登录、注册和找回密码。

![登录页](Docs/assets/screenshots/login.png)

### 首页工作台

登录后进入统一工作台，可进入 AI 助教、我的班级、RAG 知识库和个人中心。

![首页](Docs/assets/screenshots/home.png)

### AI 助教

AI 助教面向考研英语辅导场景，支持多轮对话、历史会话切换、Markdown 渲染和流式回复。RAG 检索在后端自动完成，学生侧不感知知识库和检索过程。

![AI 助教](Docs/assets/screenshots/ai-assistant.png)

### 班级管理

教师可以创建和管理班级，学生可以通过班级码加入学习空间。班级模块支持创建、编辑、启停、成员管理、备注和助教身份设置。

![班级管理](Docs/assets/screenshots/classroom.png)

### RAG 知识库管理

管理员可以上传知识文档、写入向量库，并通过召回测试验证问题能否命中正确知识片段。

![RAG 知识库](Docs/assets/screenshots/rag-admin.png)

## 核心功能

### 1. 用户与账号体系

用户模块提供完整的账号生命周期能力：

- 账号注册：支持账号、密码、确认密码、邮箱验证码。
- 登录方式：支持账号密码登录和邮箱验证码登录。
- 邮箱验证：注册、登录、找回密码、修改密码等场景复用验证码能力。
- 找回密码：通过绑定邮箱验证身份后重置密码。
- 个人资料：支持昵称、手机号、性别、头像等资料维护。
- 修改密码：支持旧密码校验和邮箱验证码确认。
- 会话保持：使用 Spring Session + Redis 保存登录状态。

### 2. 班级空间

班级模块服务于教师和学生的学习组织关系：

- 教师创建班级，生成班级码和加入密码。
- 教师可编辑班级名称、简介、封面、人数上限、加入开关和过期时间。
- 教师可查看创建的班级列表和学生列表。
- 教师可移除学生、修改学生备注、设置或取消助教身份。
- 学生可通过班级码和加入密码加入班级。
- 学生可查看已加入班级、修改自己的班级备注、退出班级。
- 管理员拥有更高权限，可参与班级管理。

### 3. AI 助教

AI 助教是平台的核心学习入口，当前定位为考研英语专项辅导老师：

- 支持创建会话和继续历史会话。
- 支持流式输出，前端通过 SSE 实时渲染回答。
- 支持会话列表、会话重命名、会话删除。
- 支持历史消息分页加载。
- 使用 Redis 保存 LangChain4j 对话记忆，支持多轮上下文。
- 创建会话时可通过 AI 自动生成简短标题。
- 系统提示词约束 AI 以中文教学方式回答，覆盖词汇、语法、长难句、阅读、翻译、写作等考研英语场景。

### 4. RAG 知识库

RAG 知识库为 AI 助教提供后端增强能力。

管理员侧能力：

- 上传 docx 知识文档。
- 查看文档原名、保存名、大小、入库状态、切片数量、向量数量、更新时间。
- 手动触发文档入库。
- 入库失败时记录错误信息，便于排查。
- 输入测试问题，查看向量库召回的知识片段和相似度。

入库流程：

```text
上传 docx
  -> 保存原始文件
  -> 记录 rag_document
  -> 解析文档
  -> 递归切片
  -> 补充 documentId / fileName / chunkIndex 元数据
  -> 批量生成 embedding
  -> 写入 Qdrant
  -> 更新入库状态、切片数和向量数
```

对话融合流程：

```text
学生提问
  -> 后端检索 Qdrant
  -> 召回相关知识片段
  -> 作为隐藏补充信息注入大模型
  -> AI 流式回答
  -> AI 消息入库
  -> reference_docs 保存本轮引用片段
```

设计约束：

- 学生侧不展示参考资料。
- AI 回复中不暴露 RAG、向量数据库、检索过程、知识库等实现细节。
- 召回引用只写入 `chat_message.reference_docs`，用于后端追踪和质量分析。

### 5. RAG 召回与异常处理

当前版本使用 Qdrant HTTP 搜索接口完成召回测试和 AI 对话检索。这样可以直接使用 Qdrant 返回的 `score` 和 `payload`，避免在本地重新计算向量相似度。

已处理的问题：

- LangChain4j 默认 Qdrant retriever 在某些结果不返回 vector 时，可能出现 `0` 维向量与 `1024` 维向量比较异常。
- 当前实现改为直接调用 Qdrant HTTP 搜索，设置 `with_payload=true`、`with_vector=false`，避免该问题。
- 检索异常时，AI 对话会降级为原有模型能力，不阻断用户使用。

## 技术栈

### 后端

- Java 21
- Spring Boot 3.5
- MyBatis-Plus
- MySQL
- Redis / Spring Session
- LangChain4j
- Qdrant
- OpenAI-compatible Embedding API
- Tencent COS
- Knife4j / springdoc-openapi

### 前端

- Vue 3
- TypeScript
- Vite
- Pinia
- Vue Router
- Ant Design Vue
- Axios
- Markdown-It

## 项目结构

```text
knowledge-hub
├── Docs/                                  # 项目文档
│   └── AI助教智能辅导模块/
├── Knowledge-Hub-frontend/                # Vue 前端
│   ├── src/api/                           # 前端接口封装
│   ├── src/components/layout/             # 主布局
│   ├── src/router/                        # 路由配置
│   ├── src/stores/                        # Pinia 状态
│   ├── src/types/                         # TypeScript 类型
│   └── src/views/                         # 页面
├── sql/                                   # 建表脚本
├── src/main/java/org/example/knowledgehub/
│   ├── ai/                                # AI 助教与 RAG 融合
│   ├── annotation/                        # 权限注解
│   ├── aop/                               # 权限拦截
│   ├── config/                            # Spring 配置
│   ├── controller/                        # REST API
│   ├── exception/                         # 异常处理
│   ├── mapper/                            # MyBatis Mapper
│   ├── model/                             # DTO / VO / Entity / Enum
│   ├── service/                           # 业务接口
│   └── service/impl/                      # 业务实现
└── src/main/resources/
    ├── application.yml                    # 应用配置
    └── prompt/                            # AI 提示词
```

## 快速启动

### 1. 准备基础服务

需要本地或远程准备：

- MySQL
- Redis
- Qdrant
- Embedding API 服务
- LLM Chat API 服务

执行 SQL：

```bash
sql/create_table_user.sql
sql/create_table_email_verification.sql
sql/create_table_classroom.sql
sql/create_AI_chat.sql
sql/create_table_rag_document.sql
```

### 2. 修改后端配置

配置文件：

```text
src/main/resources/application.yml
```

重点检查：

- MySQL 地址、用户名和密码。
- Redis 地址和 database。
- 服务端口和 context-path。
- LLM API 配置。
- Embedding API 配置。
- Qdrant host、grpcPort、restPort、collectionName。
- Tencent COS 配置。
- 邮箱 SMTP 配置。

### 3. 启动后端

```bash
mvn spring-boot:run
```

默认后端地址：

```text
http://localhost:8123/api
```

### 4. 启动前端

```bash
cd Knowledge-Hub-frontend
npm install
npm run dev
```

默认前端地址：

```text
http://localhost:5173
```

### 5. 构建前端

```bash
cd Knowledge-Hub-frontend
npm run build
```

## 主要接口

### 用户模块

- `POST /api/user/register`：注册
- `POST /api/user/loginByAccount`：账号密码登录
- `POST /api/user/loginByEmail`：邮箱验证码登录
- `GET /api/user/get/login`：获取当前登录用户
- `GET /api/user/get`：获取个人资料
- `PUT /api/user/update`：修改个人资料
- `PUT /api/user/update/password`：修改密码
- `PUT /api/user/forget/password`：找回密码
- `POST /api/email/sendCode`：发送邮箱验证码

### 班级模块

- `POST /api/classroom/create`：创建班级
- `POST /api/classroom/teacher/list`：教师创建的班级列表
- `PUT /api/classroom/update`：编辑班级
- `POST /api/classroom/join`：加入班级
- `POST /api/classroom/my/list`：我加入的班级列表
- `POST /api/classroom/exit`：退出班级
- `POST /api/classroom/{classId}/students`：学生列表
- `POST /api/classroom/remove-student`：移除学生
- `POST /api/classroom/assistant/set`：设置助教
- `POST /api/classroom/assistant/cancel`：取消助教

### AI 助教模块

- `POST /api/ai/add`：创建 AI 会话
- `POST /api/ai/chat/stream`：AI 流式对话
- `POST /api/ai/delete`：删除会话
- `POST /api/ai/conversation/rename`：重命名会话
- `GET /api/ai/conversation/list`：会话列表
- `GET /api/ai/conversation/history/{conversationId}`：分页查询会话历史

### RAG 管理模块

- `POST /api/admin/rag/documents/upload`：上传知识文档
- `GET /api/admin/rag/documents/list`：知识文档列表
- `POST /api/admin/rag/documents/{documentId}/ingest`：文档入库
- `POST /api/admin/rag/search-test`：召回测试

## 相关文档

- [AI 助教智能辅导模块开发计划](Docs/AI助教智能辅导模块/AI助教智能辅导模块开发计划.md)
- [RAG 知识库与 AI 对话融合开发沉淀](Docs/AI助教智能辅导模块/RAG知识库与AI对话融合开发沉淀.md)
- [用户模块 API 需求文档](Docs/用户模块/用户模块API需求文档.md)
- [用户模块 API 接口文档（前端版）](Docs/用户模块/用户模块API接口文档（前端版）.md)

## 作者与版权

Copyright © Hyeonjin.

GitHub：[https://github.com/Heonjin33](https://github.com/Heonjin33)

## 当前边界

- RAG 文档当前仅支持 docx。
- 文档入库当前为手动触发，尚未接入异步任务队列。
- RAG 暂未按班级、课程或用户权限过滤知识片段。
- `reference_docs` 已后端落库，但前端不展示。
- 当前召回使用 Qdrant 原始相似度排序，暂未接入 rerank。

## 后续方向

- 支持 PDF、Markdown、TXT 等更多资料格式。
- 文档入库改造为异步任务，增加进度展示。
- 增加知识库文档删除，并同步删除 Qdrant point。
- 将 RAG metadata 扩展到班级和课程维度，实现权限过滤。
- 引入 rerank 或混合检索，提高召回质量。
- 增加 AI 回答质量评估与 RAG 召回评测用例。
