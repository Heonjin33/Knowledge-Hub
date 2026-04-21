# Session 存入 Redis 开发文档

## 一、需求背景

Spring Boot 默认使用**内存（HttpSession 默认实现）**存储用户登录态。服务器重启后内存丢失，导致用户被迫重新登录。

引入 Redis 作为 Session 存储后端后，登录态数据持久化到 Redis，重启服务器不影响用户登录状态。

---

## 二、技术方案

使用 **Spring Session + Redis** 实现分布式 Session 管理。

- `spring-session-data-redis`：接管 Session 的存储策略，将 Session 数据序列化后存入 Redis
- `spring-boot-starter-data-redis`：提供 Redis 连接能力，是 `spring-session-data-redis` 的底层依赖

---

## 三、修改文件清单

| 文件路径 | 修改内容 |
|----------|----------|
| `pom.xml` | 新增 `spring-session-data-redis` 与 `spring-boot-starter-data-redis` 依赖 |
| `application.yml` | 新增 Redis 连接配置与 Session 存储类型配置 |
| `model/entity/User.java` | 添加 `implements Serializable`，确保 Session 序列化兼容 |

> **无需修改任何 Java 业务代码**。原有 `HttpSession.setAttribute / getAttribute` 调用保持不变，Spring Session 自动切换存储后端。

---

## 四、配置说明

### 4.1 Maven 依赖（`pom.xml`）

```xml
<!-- Spring Session + Redis -->
<dependency>
    <groupId>org.springframework.session</groupId>
    <artifactId>spring-session-data-redis</artifactId>
</dependency>

<!-- Redis 连接支持 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
```

> `spring-session-data-redis` 只负责 Session 存储策略，底层连接能力由 `spring-boot-starter-data-redis` 提供，两者必须同时引入。

### 4.2 配置文件（`application.yml`）

```yaml
spring:
  data:
    redis:
      host: localhost        # Redis 服务器地址
      port: 6379             # Redis 端口
      database: 1            # 使用的 Redis 数据库编号
      ttl: 3600              # TTL 配置（Spring Session 以 timeout 为准，此处仅供参考）
  session:
    store-type: redis       # 关键配置：指定 Session 存储后端为 Redis
    timeout: 2592000         # Session 过期时间：2592000 秒 = 30 天

server:
  servlet:
    session:
      cookie:
        max-age: 2592000    # 前端 Cookie 过期时间（30 天），需与 session.timeout 保持一致
```

### 4.3 序列化改造（`User.java`）

Spring Session Redis 默认使用 Java 原生序列化（`JavaSerializer`），存入 Redis 的对象必须实现 `java.io.Serializable`。对 `User` 实体类添加接口实现：

```java
public class User implements Serializable {
    // ...
}
```

`User` 所有字段均为基本类型、包装类型、`String`、`LocalDateTime`，天然满足序列化要求，无需额外处理。

---

## 五、运行机制

### 5.1 用户登录时

用户登录成功后，`UserServiceImpl.userLogin()` 中执行：

```java
httpServletRequest.getSession().setAttribute(USER_LOGIN_STATE, user);
```

Spring Session 拦截此调用，将 `User` 对象序列化后存入 Redis，Key 格式为：

```
spring:session:sessions:{sessionId}
```

同时在 Redis 中创建以下关联 Key：
- `spring:session:sessions:{sessionId}:indexes:org.springframework.session.FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME:{username}` — 按用户名快速查找 Session
- `spring:session:sessions:{sessionId}:data` — Session 数据本体
- `spring:session:sessions:{sessionId}:creationTime` / `:maxInactiveInterval` / `:lastAccessedTime` — 元数据

### 5.2 用户后续请求时

请求携带 Cookie 中的 `JSESSIONID`，Spring Session 根据 `sessionId` 从 Redis 中反序列化数据，无需查询数据库，`getLoginUser()` 即可获取当前登录用户。

### 5.3 服务器重启后

Redis 中的 Session 数据独立于应用进程存在，重启后仍然有效。用户携带有效 Cookie 访问时，Spring Session 自动从 Redis 恢复登录态，无需重新登录。

### 5.4 Redis 连接失败时

若 Redis 不可达，应用启动或首次 Session 写入时会报错。建议确保 Redis 服务正常运行后再启动应用。

---

## 六、Redis 中的数据验证

启动应用并登录后，可通过 Redis CLI 验证 Session 是否已存入：

```bash
# 查看所有 Session Key
redis-cli -n 1 KEYS "spring:session:*"

# 查看某个 Session 的数据（替换 {sessionId} 为实际值）
redis-cli -n 1 GET "spring:session:sessions:{sessionId}:data"

# 按用户名查找 Session
redis-cli -n 1 KEYS "*:PRINCIPAL_NAME_INDEX_NAME:*"
```

---

## 七、注意事项

1. **Redis 密码**：若 Redis 设置了密码，需在 `spring.data.redis` 下补充 `password` 字段；本地开发未设密码可忽略。
2. **序列化兼容性**：所有存入 Session 的对象（含 `User`）均需实现 `Serializable`。如果后续存入其他自定义对象，注意保持字段可序列化。
3. **Redis 连接池**：默认使用 Lettuce 连接池，开发环境够用；高并发场景建议在 `application.yml` 中配置 `spring.data.redis.lettuce.pool` 连接池参数。
4. **多节点部署**：用户登录后访问不同节点时，Redis Session 可实现分布式共享，无需 sticky session，是分布式部署的基础。
5. **Session 过期**：Redis 中的 Session 按 `timeout: 2592000`（30天）过期，超时后 Redis 自动删除；用户也可主动调用 `/user/logout` 注销，清除 Session。
