# AI 助教 ChatModel 多实例并发改造

> 日期：2026-05-10
> 模块：AI 助教智能辅导模块
> 范围：ChatModel 单例改 prototype，支持多并发对话

## 1. 问题背景

### 1.1 原有问题

`langchain4j-open-ai-spring-boot-starter` 自动配置的 `ChatModel` 和 `StreamingChatModel` 是 **Spring 单例 Bean**。

LangChain4j 底层通过 HTTP 调用大模型 API，在高并发场景下，所有用户请求都会在同一个模型实例上排队等待：

```
User A ─┐
User B ─┼─► [Singleton ChatModel] ──► HTTP ──► DeepSeek API
User C ─┘
```

这导致用户 B 的请求必须等用户 A 的请求完成后才能发送，造成响应延迟和并发瓶颈。

### 1.2 解决思路

采用 **Spring Prototype 作用域 + ObjectFactory 延迟获取** 的工厂模式：

```
User A ──► ObjectFactory.getObject() ──► ChatModel #A
User B ──► ObjectFactory.getObject() ──► ChatModel #B
User C ──► ObjectFactory.getObject() ──► ChatModel #C
```

每次调用 `getObject()` 都会从 Spring 容器获取一个新的 `ChatModel` 实例，实现真正的并发隔离。

## 2. 改造方案

### 2.1 核心思路

- 将 `ChatModel` 和 `StreamingChatModel` 从单例 Bean 改为 **prototype 作用域**
- 配合 `ObjectFactory<T>` 延迟获取，每次请求创建新实例
- `AiChatGeneratorServiceFactory` 改为**按需创建**模式（从 `@Configuration` + `@Bean` 改为 `@Component` + 方法调用）
- 排除 `langchain4j-open-ai-spring-boot-starter` 的自动配置类

### 2.2 关键点：为什么必须用 `@Component` + 方法调用，而不是 `@Configuration` + `@Bean`？

这是最容易踩的坑。

`@Configuration` + `@Bean` 的组合中，`@Bean` 方法在 Spring 启动时只执行一次，之后 Spring 会缓存方法返回的对象。即使 `@Bean` 方法内部调用了 `ObjectFactory.getObject()`（返回 prototype 实例），**缓存的是这次调用返回的对象**，后续所有请求拿到的仍是同一个实例。

```
❌ 错误做法：
@Configuration
class Factory {
    @Bean  // 启动时只执行一次，缓存返回值
    public AiChatGeneratorService service() {
        // 内部调用 chatModelFactory.getObject() 只执行一次
        return AiServices.builder(...).chatModel(chatModelFactory.getObject()).build();
    }
}

正确做法：
✅ @Component
class Factory {
    public AiChatGeneratorService createService() {
        // 每次调用都创建新的
        return AiServices.builder(...).chatModel(chatModelFactory.getObject()).build();
    }
}
```

## 3. 修改的文件清单

| 文件 | 操作 | 说明 |
|------|------|------|
| `KnowledgeHubApplication.java` | 修改 | 新增排除 `AutoConfig` 自动配置类 |
| `ai/config/ChatModelConfig.java` | 新增 | 定义 prototype ChatModel 和 StreamingChatModel Bean |
| `ai/AiChatGenerator/AiChatGeneratorServiceFactory.java` | 重构 | 从 `@Configuration` + `@Bean` 改为 `@Component` + `ObjectFactory` |
| `ai/AiChatGenerator/AiChatGeneratorFacade.java` | 修改 | 调用方法名从 `getAiChatGeneratorService` 改为 `createChatService` 等 |

## 4. 详细改造步骤

### 4.1 排除自动配置

**文件：** `KnowledgeHubApplication.java`

原配置排除了 RedisEmbeddingStore 的自动配置，新增排除 LangChain4j OpenAI 的自动配置类：

```java
@SpringBootApplication(exclude = {
    RedisEmbeddingStoreAutoConfiguration.class,
    AutoConfig.class  // dev.langchain4j.openai.spring.AutoConfig
})
```

`AutoConfig` 是 `langchain4j-open-ai-spring-boot-starter` 中的自动配置类，负责根据 `langchain4j.open-ai.chat-model.*` 配置自动注册单例 `ChatModel` 和 `StreamingChatModel` Bean。

### 4.2 创建 ChatModelConfig 配置类

**文件：** `src/main/java/org/example/knowledgehub/ai/config/ChatModelConfig.java`（新增）

关键设计：

1. 通过 `@ConfigurationProperties(prefix = "langchain4j.open-ai")` 绑定 YAML 配置
2. 定义 `chatModel` 和 `streamingChatModel` 两个内部配置类，分别对应非流式和流式模型参数
3. 两个 Bean 都标注 `@Scope("prototype")`，每次获取都是新实例
4. 非流式模型使用 `OpenAiChatModel`，流式模型使用 `OpenAiStreamingChatModel`（两者是不同的类，不能共用）

```java
@Configuration
@ConfigurationProperties(prefix = "langchain4j.open-ai")
public class ChatModelConfig {

    private ChatModelProperties chatModel = new ChatModelProperties();
    private StreamingChatModelProperties streamingChatModel = new StreamingChatModelProperties();

    @Bean
    @Scope("prototype")
    public ChatModel chatModel() {
        return OpenAiChatModel.builder()
                .baseUrl(chatModel.getBaseUrl())
                .apiKey(chatModel.getApiKey())
                .modelName(chatModel.getModelName())
                .logRequests(chatModel.getLogRequests())
                .logResponses(chatModel.getLogResponses())
                .maxTokens(chatModel.getMaxTokens())
                .build();
    }

    @Bean
    @Scope("prototype")
    public StreamingChatModel streamingChatModel() {
        return OpenAiStreamingChatModel.builder()
                .baseUrl(streamingChatModel.getBaseUrl())
                .apiKey(streamingChatModel.getApiKey())
                .modelName(streamingChatModel.getModelName())
                .logRequests(streamingChatModel.getLogRequests())
                .logResponses(streamingChatModel.getLogResponses())
                .maxTokens(streamingChatModel.getMaxTokens())
                .build();
    }
}
```

### 4.3 重构 AiChatGeneratorServiceFactory

**文件：** `ai/AiChatGenerator/AiChatGeneratorServiceFactory.java`

改造要点：

1. `@Configuration` 改为 `@Component`，不再使用 `@Bean` 方法注册单例服务
2. 注入 `ObjectFactory<ChatModel>` 和 `ObjectFactory<StreamingChatModel>`，不再直接注入 `ChatModel`
3. 新增 `createChatService()` 和 `createConversationTitleService()` 两个方法，每次调用都通过 `ObjectFactory` 获取新的模型实例，然后构建新的 `AiChatGeneratorService`

```java
@Component
public class AiChatGeneratorServiceFactory {

    @Resource
    private ObjectFactory<ChatModel> chatModelFactory;

    @Resource
    private ObjectFactory<StreamingChatModel> streamingChatModelFactory;

    // 每次调用都创建新实例
    public AiChatGeneratorService createChatService() {
        return AiServices.builder(AiChatGeneratorService.class)
                .chatModel(chatModelFactory.getObject())         // 每次 new
                .streamingChatModel(streamingChatModelFactory.getObject()) // 每次 new
                .retrievalAugmentor(buildKnowledgeRetrievalAugmentor())
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(20)
                        .chatMemoryStore(redisChatMemoryStore)
                        .build())
                .build();
    }

    public AiChatGeneratorService createConversationTitleService() {
        return AiServices.builder(AiChatGeneratorService.class)
                .chatModel(chatModelFactory.getObject())  // 每次 new
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(20)
                        .chatMemoryStore(redisChatMemoryStore)
                        .build())
                .build();
    }
}
```

### 4.4 更新 AiChatGeneratorFacade 调用方

**文件：** `ai/AiChatGenerator/AiChatGeneratorFacade.java`

调用方只需将工厂方法名从 Bean 名改为新的方法名：

```java
// 改造前（通过 @Bean 注入的单例）
AiChatGeneratorService aiChatGeneratorService = aiChatGeneratorServiceFactory.getAiChatGeneratorService();

// 改造后（每次调用创建新实例）
AiChatGeneratorService aiChatGeneratorService = aiChatGeneratorServiceFactory.createChatService();
```

## 5. 并发架构图

### 改造前（单例）

```
┌─────────────────────────────────────────┐
│         ApplicationContext               │
│                                         │
│   chatModel ──► [Singleton Bean]        │
│   streamingChatModel ──► [Singleton Bean]│
└─────────────────────────────────────────┘
                      │
         ┌────────────┼────────────┐
         ▼            ▼            ▼
    [Request A]  [Request B]  [Request C]
         │            │            │
         └────────────┴────────────┘
                      │
                      ▼
              [同一 ChatModel 实例]
              [排队等待 HTTP 响应]
                      │
                      ▼
              [DeepSeek API]
```

### 改造后（prototype 多实例）

```
┌─────────────────────────────────────────┐
│         ApplicationContext               │
│                                         │
│   chatModel ──► [Prototype Bean]       │
│   streamingChatModel ──► [Prototype Bean]│
└─────────────────────────────────────────┘
         │                    │
    ObjectFactory          ObjectFactory
         │                    │
         ▼                    ▼
┌─────────────────┐  ┌─────────────────┐
│  ChatModel #1   │  │  ChatModel #2   │
│ (Request A 独有) │  │ (Request B 独有) │
└────────┬────────┘  └────────┬────────┘
         │                      │
         ▼                      ▼
   [HTTP 请求 A]        [HTTP 请求 B]
   (并行发送)            (并行发送)
         │                      │
         └──────────┬────────────┘
                    ▼
            [DeepSeek API]
```

## 6. 配置说明

配置来源仍为 `application.yml` 中的 `langchain4j.open-ai` 节点，`ChatModelConfig` 通过 `@ConfigurationProperties` 绑定：

```yaml
langchain4j:
  open-ai:
    chat-model:
      base-url: https://api.deepseek.com
      api-key: sk-xxx
      model-name: deepseek-v4-flash
      log-requests: true
      log-responses: true
    streaming-chat-model:
      base-url: https://api.deepseek.com
      api-key: sk-xxx
      model-name: deepseek-v4-flash
      log-requests: true
      log-responses: true
      max-tokens: 8192
```

注意：`streaming-chat-model` 需要额外配置 `max-tokens`，否则流式响应的 token 上限可能不足。

## 7. 注意事项

### 7.1 为什么 `OpenAiStreamingChatModel` 和 `OpenAiChatModel` 不能共用？

LangChain4j 中 `ChatModel` 和 `StreamingChatModel` 是两个不同的接口：

- `ChatModel`：同步调用，一次等待完整响应
- `StreamingChatModel`：流式调用，逐步返回 token

两者在底层 HTTP 交互模式和响应处理逻辑上有本质差异，因此必须分别用 `OpenAiChatModel` 和 `OpenAiStreamingChatModel` 构建。

### 7.2 ObjectFactory vs Provider

Spring 提供了两种延迟获取 prototype Bean 的方式：

| 方式 | 包 | 说明 |
|------|------|------|
| `ObjectFactory<T>` | `org.springframework.beans.factory` | Spring 专用，功能丰富 |
| `Provider<T>` | `jakarta.inject` (JSR-330) | Java 标准，跨容器可移植 |

本项目使用 `ObjectFactory`，两者效果一致。

### 7.3 连接池复用

虽然每次 `new OpenAiChatModel` 会创建新的 Java 对象，但 LangChain4j 底层使用 OkHttp HTTP Client。**OkHttp 自身持有连接池**，即使创建多个 ChatModel 实例，底层的 TCP 连接会被 OkHttp 连接池自动复用，不会每次请求都新建 TCP 连接。因此性能开销可控。

### 7.4 API 限流

多个实例并发可能超过 DeepSeek API 的 QPS 限制。建议后续在服务层加 `Semaphore` 或 `RateLimiter` 控制并发量，保护下游 API。

## 8. 验证记录

```bash
mvn compile -q
```

编译通过，未报错。

建议手工验证流程：

1. 启动后端服务。
2. 用两个不同浏览器/账号同时发起 AI 对话请求。
3. 观察日志中是否出现两条不同的 `[ChatModelConfig] 创建新的 ChatModel prototype 实例` 记录。
4. 确认两个请求的响应是并行返回的，不互相阻塞。

## 9. 当前实现边界

- 当前实例数无上限，高并发场景下可能创建过多实例，建议后续加限流。
- 未实现连接池预热，首次请求有额外建连延迟。
- 未做实例复用池化，每次请求结束后实例由 GC 回收。

## 10. 后续优化方向

1. 在 `AiChatGeneratorServiceFactory` 层加 `Semaphore` 控制最大并发实例数。
2. 实现连接池预热，服务启动时预先创建 N 个实例。
3. 实现实例复用池（对象池），用完归还而非丢弃，减少 GC 压力。
4. 升级为异步响应式调用（`StreamingChatModel` + `CompletableFuture`），从根本上消除阻塞。
