# 知学 · 师生智能学习平台

知学是一个面向师生协作学习场景的智能学习平台，围绕用户账号、班级空间、AI 助教和 RAG 知识库构建。平台支持教师创建班级、学生加入学习空间、用户维护个人资料，并通过 AI 助教提供考研英语专项辅导。管理员可以维护 RAG 知识库，将课程资料写入向量数据库，让 AI 助教在后端自动结合知识片段进行回答。

## 功能总览

- 用户账号：账号注册、账号密码登录、邮箱验证码登录、找回密码、修改密码、个人资料维护、头像上传。
- 班级空间：教师创建班级、编辑班级、启停班级、删除班级、学生通过班级码加入、退出班级、学生列表管理、成员备注、助教身份设置；班级空间内支持公告、共享文件、文件预览、成员头像墙和班级日历。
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

教师可以创建和管理班级，学生可以通过班级码加入学习空间。班级模块支持创建、编辑、启停、成员管理、备注、助教身份设置，并可进入班级空间查看公告、共享文件、成员和日历。

![班级管理](Docs/assets/screenshots/classroom.png)

### 班级空间

![班级空间](Docs/assets/screenshots/classroom-space.png)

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

- 教师创建班级，生成班级码，并可设置 6 位加入密码。
- 教师可编辑班级名称、简介、封面、人数上限、加入开关、加入密码和过期时间。
- 教师可查看创建的班级列表和学生列表。
- 教师可移除学生、修改学生备注、设置或取消助教身份。
- 学生可通过班级码和加入密码加入班级。
- 学生可查看已加入班级、修改自己的班级备注、退出班级。
- 班级空间支持公告发布、编辑、撤回、删除、已读标记和阅读状态统计。
- 班级空间支持共享文件上传、下载、删除；图片和 PDF 可在线预览，其他格式提示下载。
- 班级空间成员区域以头像和群备注展示，完整成员列表支持滚动加载。
- 班级日历支持考试、课程、作业、其他四类事件，用不同颜色展示缩略图和完整日历。
- 管理员拥有更高权限，可参与班级管理。

班级空间权限边界：

| 能力 | 权限 |
|------|------|
| 查看班级空间 | 班级正常成员或管理员 |
| 上传/删除共享文件 | 老师或管理员 |
| 下载/预览共享文件 | 班级正常成员或管理员 |
| 发布公告 | 老师、助教或管理员 |
| 查看公告阅读状态 | 老师或管理员 |
| 新增/编辑/删除日历事件 | 老师或管理员 |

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
│   ├── README.md                          # 模块索引
│   ├── AI Harness模块/
│   ├── AI助教智能辅导模块/
│   ├── RAG知识库模块/
│   ├── 动态广场模块/
│   ├── 班级模块/
│   ├── 用户模块/
│   └── assets/                            # 文档配图
├── Knowledge-Hub-frontend/                # Vue 前端
│   ├── src/api/                           # 前端接口封装
│   ├── src/components/layout/             # 主布局
│   ├── src/router/                        # 路由配置
│   ├── src/stores/                        # Pinia 状态
│   ├── src/types/                         # TypeScript 类型
│   └── src/views/                         # 页面
├── sql/                                   # 建表脚本
├── src/main/java/org/example/knowledgehub/
│   ├── ai/                                # AI Harness、业务场景与知识库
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

[项目文档索引](Docs/README.md) · [AI Harness 维护指南](Docs/AI%20Harness模块/AI%20Harness%20维护指南.md)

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
sql/create_table_class_space.sql
sql/create_AI_chat.sql
sql/create_table_rag_document.sql
```

如果是从旧版本数据库升级，需要额外执行：

```bash
sql/alter_classroom_join_password.sql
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

## 作者与版权

Copyright © Hyeonjin.

GitHub：[https://github.com/Heonjin33](https://github.com/Heonjin33)
