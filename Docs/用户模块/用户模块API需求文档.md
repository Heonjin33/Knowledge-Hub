# 知识问答平台 - 用户模块 API 需求文档

## 一、概述

本文档定义知识问答平台用户模块的所有 API 接口，涵盖用户认证、个人信息管理、管理员功能、VIP 会员体系等核心功能模块。

---

## 二、技术约束


| 项目           | 说明                                       |
| ------------ | ---------------------------------------- |
| **基础框架**     | Spring Boot 3.x + MyBatis-Plus           |
| **通信协议**     | HTTP，JSON 格式                             |
| **认证方式**     | Session + Cookie（当前），后续建议迁移至 Redis + JWT |
| **字符编码**     | UTF-8                                    |
| **Base URL** | `/user`                                  |


---

## 三、统一响应规范

所有接口均返回统一结构：

```json
{
  "code": 0,
  "data": {},
  "message": "操作成功"
}
```


| 字段        | 类型     | 说明                      |
| --------- | ------ | ----------------------- |
| `code`    | int    | 状态码，`0` 表示成功，非 `0` 表示失败 |
| `data`    | object | 响应数据，失败时为 `null`        |
| `message` | string | 操作描述信息                  |


---

## 四、错误码定义


| 错误码   | 说明     |
| ----- | ------ |
| 0     | 成功     |
| 40000 | 参数错误   |
| 40100 | 未登录    |
| 40101 | 无权限    |
| 50000 | 系统内部错误 |
| 50001 | 操作失败   |


---

## 五、API 详细说明

### 5.1 认证模块

#### 5.1.1 用户注册

**接口路径**：`POST /user/register`

**请求体**：

```json
{
  "userAccount": "string",
  "userPassword": "string",
  "checkPassword": "string"
}
```


| 参数              | 类型     | 必填  | 说明          |
| --------------- | ------ | --- | ----------- |
| `userAccount`   | string | 是   | 用户账号，最少 4 位 |
| `userPassword`  | string | 是   | 密码，最少 6 位   |
| `checkPassword` | string | 是   | 确认密码，与密码一致  |


**成功响应**：

```json
{
  "code": 0,
  "data": 1234567890,
  "message": "注册成功"
}
```

**失败响应**（账号已存在）：

```json
{
  "code": 40000,
  "data": null,
  "message": "该用户名已存在"
}
```

---

#### 5.1.2 用户登录

**接口路径**：`POST /user/login`

**请求头**：`Content-Type: application/json`

**请求体**：

```json
{
  "userAccount": "string",
  "userPassword": "string"
}
```


| 参数             | 类型     | 必填  | 说明   |
| -------------- | ------ | --- | ---- |
| `userAccount`  | string | 是   | 用户账号 |
| `userPassword` | string | 是   | 用户密码 |


**成功响应**：

```json
{
  "code": 0,
  "data": {
    "id": 1234567890,
    "account": "admin",
    "nickname": "知友12345",
    "avatar": "https://example.com/avatar.png",
    "role": "user",
    "createTime": "2026-04-01T10:00:00",
    "updateTime": "2026-04-01T10:00:00"
  },
  "message": "登录成功"
}
```

---

#### 5.1.3 用户注销

**接口路径**：`POST /user/logout`

**请求头**：`Cookie: SESSION=xxx`

**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "注销成功"
}
```

---

#### 5.1.4 发送验证码

**接口路径**：`POST /user/sendCode`

**请求体**：

```json
{
  "type": "email | phone",
  "value": "string"
}
```


| 参数      | 类型     | 必填  | 说明                      |
| ------- | ------ | --- | ----------------------- |
| `type`  | string | 是   | 验证码类型，`email` 或 `phone` |
| `value` | string | 是   | 邮箱地址或手机号                |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "验证码已发送"
}
```

**业务规则**：

- 验证码有效期：5 分钟
- 同一账号同一类型验证码，60 秒内不可重复发送
- 验证码存储建议使用 Redis，键名格式：`code:{type}:{value}`

---

#### 5.1.5 忘记密码（验证码重置）

**接口路径**：`POST /user/forget/password`

**请求体**：

```json
{
  "account": "string",
  "type": "email | phone",
  "value": "string",
  "code": "string",
  "newPassword": "string",
  "checkPassword": "string"
}
```


| 参数              | 类型     | 必填  | 说明                      |
| --------------- | ------ | --- | ----------------------- |
| `account`       | string | 是   | 用户账号                    |
| `type`          | string | 是   | 验证码类型，`email` 或 `phone` |
| `value`         | string | 是   | 接收验证码的邮箱或手机号            |
| `code`          | string | 是   | 6 位验证码                  |
| `newPassword`   | string | 是   | 新密码，最少 6 位              |
| `checkPassword` | string | 是   | 确认新密码，与新密码一致            |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "密码重置成功"
}
```

---

#### 5.1.6 OAuth2 第三方登录

**接口路径**：`GET /user/oauth2/{provider}`

**路径参数**：`provider` - 第三方平台标识，如 `wechat`、`github`

**说明**：跳转到第三方授权页面，授权成功后回调并写入 Session。

---

### 5.2 用户信息模块

#### 5.2.1 获取当前登录用户

**接口路径**：`GET /user/get/login`

**请求头**：`Cookie: SESSION=xxx`

**成功响应**：

```json
{
  "code": 0,
  "data": {
    "id": 1234567890,
    "account": "admin",
    "nickname": "知友12345",
    "avatar": "https://example.com/avatar.png",
    "role": "user",
    "createTime": "2026-04-01T10:00:00",
    "updateTime": "2026-04-01T10:00:00"
  },
  "message": "操作成功"
}
```

---

#### 5.2.2 获取用户完整详情

**接口路径**：`GET /user/detail`

**请求头**：`Cookie: SESSION=xxx`

**成功响应**：

```json
{
  "code": 0,
  "data": {
    "id": 1234567890,
    "account": "admin",
    "nickname": "知友12345",
    "phone": "13800138000",
    "email": "user@example.com",
    "avatar": "https://example.com/avatar.png",
    "gender": 1,
    "status": 1,
    "role": "vip",
    "vipStatus": {
      "isVip": true,
      "vipLevel": 1,
      "openTime": "2026-04-01T10:00:00",
      "expireTime": "2027-04-01T10:00:00",
      "remainDays": 350
    },
    "createTime": "2026-04-01T10:00:00",
    "updateTime": "2026-04-01T10:00:00"
  },
  "message": "操作成功"
}
```

---

#### 5.2.3 根据 ID 查询用户

**接口路径**：`GET /user/get/{id}`

**路径参数**：`id` - 用户唯一标识

**成功响应**：

```json
{
  "code": 0,
  "data": {
    "id": 1234567890,
    "account": "admin",
    "nickname": "知友12345",
    "avatar": "https://example.com/avatar.png",
    "role": "user",
    "createTime": "2026-04-01T10:00:00"
  },
  "message": "操作成功"
}
```

---

#### 5.2.4 更新个人信息

**接口路径**：`PUT /user/update`

**请求头**：`Cookie: SESSION=xxx`

**请求体**：

```json
{
  "nickname": "string",
  "avatar": "string",
  "gender": 1
}
```


| 参数         | 类型     | 必填  | 说明                    |
| ---------- | ------ | --- | --------------------- |
| `nickname` | string | 否   | 昵称，最多 50 字            |
| `avatar`   | string | 否   | 头像 URL                |
| `gender`   | int    | 否   | 性别：`0`-未知，`1`-男，`2`-女 |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "更新成功"
}
```

---

#### 5.2.5 修改密码

**接口路径**：`PUT /user/update/password`

**请求头**：`Cookie: SESSION=xxx`

**请求体**：

```json
{
  "oldPassword": "string",
  "newPassword": "string",
  "checkPassword": "string"
}
```


| 参数              | 类型     | 必填  | 说明         |
| --------------- | ------ | --- | ---------- |
| `oldPassword`   | string | 是   | 旧密码        |
| `newPassword`   | string | 是   | 新密码，最少 6 位 |
| `checkPassword` | string | 是   | 确认新密码      |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "密码修改成功"
}
```

---

#### 5.2.6 上传头像

**接口路径**：`POST /user/avatar/upload`

**请求头**：`Cookie: SESSION=xxx`、`Content-Type: multipart/form-data`

**请求体**：表单字段 `file`，支持 `jpg`、`png`、`gif`，大小限制 2MB

**成功响应**：

```json
{
  "code": 0,
  "data": {
    "avatar": "https://oss.example.com/avatar/123456.png"
  },
  "message": "上传成功"
}
```

**技术要求**：

- 文件存储建议使用 OSS（阿里云）或 MinIO
- 上传前需校验文件类型和大小
- 建议对图片进行压缩和裁剪优化

---

#### 5.2.7 绑定/更换手机号

**接口路径**：`POST /user/phone/bind`

**请求头**：`Cookie: SESSION=xxx`

**请求体**：

```json
{
  "phone": "string",
  "code": "string"
}
```


| 参数      | 类型     | 必填  | 说明      |
| ------- | ------ | --- | ------- |
| `phone` | string | 是   | 11 位手机号 |
| `code`  | string | 是   | 6 位验证码  |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "手机号绑定成功"
}
```

---

#### 5.2.8 绑定/更换邮箱

**接口路径**：`POST /user/email/bind`

**请求头**：`Cookie: SESSION=xxx`

**请求体**：

```json
{
  "email": "string",
  "code": "string"
}
```


| 参数      | 类型     | 必填  | 说明     |
| ------- | ------ | --- | ------ |
| `email` | string | 是   | 邮箱地址   |
| `code`  | string | 是   | 6 位验证码 |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "邮箱绑定成功"
}
```

---

### 5.3 管理员模块

> 以下接口均需登录且角色为 `admin`，通过 `@AuthCheck(mustRole = "admin")` 注解控制。

#### 5.3.1 管理员创建用户

**接口路径**：`POST /user/add`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**请求体**：

```json
{
  "nickName": "string",
  "account": "string",
  "avatar": "string",
  "role": "user | vip"
}
```


| 参数         | 类型     | 必填  | 说明             |
| ---------- | ------ | --- | -------------- |
| `nickName` | string | 是   | 用户昵称           |
| `account`  | string | 是   | 用户账号，最少 4 位，唯一 |
| `avatar`   | string | 否   | 头像 URL         |
| `role`     | string | 否   | 角色，默认 `user`   |


**成功响应**：

```json
{
  "code": 0,
  "data": 1234567890,
  "message": "创建成功"
}
```

**说明**：新建用户默认密码为 `12345678`，管理员应引导用户首次登录后修改密码。

---

#### 5.3.2 分页查询用户列表

**接口路径**：`GET /user/list`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**Query 参数**：


| 参数          | 类型     | 必填  | 说明                        |
| ----------- | ------ | --- | ------------------------- |
| `id`        | long   | 否   | 按用户 ID 精确查询               |
| `nickname`  | string | 否   | 按昵称模糊查询                   |
| `account`   | string | 否   | 按账号模糊查询                   |
| `role`      | string | 否   | 按角色精确查询                   |
| `current`   | int    | 否   | 当前页码，默认 `1`               |
| `pageSize`  | int    | 否   | 每页条数，默认 `10`              |
| `sortField` | string | 否   | 排序字段，如 `createTime`       |
| `sortOrder` | string | 否   | 排序方式，`ascend` 或 `descend` |


**成功响应**：

```json
{
  "code": 0,
  "data": {
    "records": [
      {
        "id": 1234567890,
        "account": "admin",
        "nickname": "管理员",
        "avatar": "https://example.com/avatar.png",
        "role": "admin",
        "createTime": "2026-04-01T10:00:00"
      }
    ],
    "total": 100,
    "current": 1,
    "pageSize": 10
  },
  "message": "操作成功"
}
```

---

#### 5.3.3 管理员更新用户

**接口路径**：`PUT /user/update/admin`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**请求体**：

```json
{
  "id": 1234567890,
  "nickname": "string",
  "avatar": "string",
  "role": "user | vip | admin"
}
```


| 参数         | 类型     | 必填  | 说明     |
| ---------- | ------ | --- | ------ |
| `id`       | long   | 是   | 用户 ID  |
| `nickname` | string | 否   | 昵称     |
| `avatar`   | string | 否   | 头像 URL |
| `role`     | string | 否   | 角色     |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "更新成功"
}
```

---

#### 5.3.4 删除用户（软删除）

**接口路径**：`DELETE /user/delete`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**请求体**：

```json
{
  "id": 1234567890
}
```

**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "删除成功"
}
```

**说明**：执行逻辑删除，`is_delete` 字段置为 `1`。

---

#### 5.3.5 禁用/启用用户账号

**接口路径**：`PUT /user/status/{id}`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**路径参数**：`id` - 用户 ID

**Query 参数**：


| 参数       | 类型  | 必填  | 说明                 |
| -------- | --- | --- | ------------------ |
| `status` | int | 是   | 账号状态：`0`-禁用，`1`-正常 |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "状态更新成功"
}
```

**业务规则**：

- 禁止禁用管理员自身账号
- 禁用后该用户无法登录，所有 API 请求返回 `40100`（未登录）
- 建议同时清理该用户的登录 Session

---

### 5.4 VIP 会员模块

> VIP 相关字段：`vip_open_time`（开通时间）、`vip_expire_time`（过期时间）、`vip_level`（等级）。

#### 5.4.1 查询当前用户 VIP 状态

**接口路径**：`GET /user/vip/status`

**请求头**：`Cookie: SESSION=xxx`

**成功响应**：

```json
{
  "code": 0,
  "data": {
    "isVip": true,
    "vipLevel": 1,
    "openTime": "2026-04-01T10:00:00",
    "expireTime": "2027-04-01T10:00:00",
    "remainDays": 350
  },
  "message": "操作成功"
}
```


| 字段           | 类型      | 说明                    |
| ------------ | ------- | --------------------- |
| `isVip`      | boolean | 是否为 VIP 用户            |
| `vipLevel`   | int     | VIP 等级，`null` 表示非 VIP |
| `openTime`   | string  | VIP 开通时间              |
| `expireTime` | string  | VIP 过期时间，`null` 表示永久  |
| `remainDays` | int     | 剩余天数，`-1` 表示永久或非 VIP  |


---

#### 5.4.2 开通 VIP

**接口路径**：`POST /user/vip/open`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限，或支付系统内部调用）

**请求体**：

```json
{
  "userId": 1234567890,
  "vipLevel": 1,
  "expireTime": "2027-04-01T10:00:00"
}
```


| 参数           | 类型     | 必填  | 说明                   |
| ------------ | ------ | --- | -------------------- |
| `userId`     | long   | 是   | 用户 ID                |
| `vipLevel`   | int    | 是   | VIP 等级，如 `1`、`2`、`3` |
| `expireTime` | string | 否   | 过期时间，为空表示永久          |


**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "VIP开通成功"
}
```

---

#### 5.4.3 VIP 续期

**接口路径**：`PUT /user/vip/renew`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**请求体**：

```json
{
  "userId": 1234567890,
  "expireTime": "2028-04-01T10:00:00"
}
```

**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "续期成功"
}
```

---

#### 5.4.4 关闭用户 VIP

**接口路径**：`PUT /user/vip/close`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**请求体**：

```json
{
  "userId": 1234567890
}
```

**成功响应**：

```json
{
  "code": 0,
  "data": true,
  "message": "VIP已关闭"
}
```

---

#### 5.4.5 查询所有 VIP 用户列表

**接口路径**：`GET /user/vip/list`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**Query 参数**：


| 参数         | 类型  | 必填  | 说明           |
| ---------- | --- | --- | ------------ |
| `vipLevel` | int | 否   | 按 VIP 等级筛选   |
| `current`  | int | 否   | 当前页码，默认 `1`  |
| `pageSize` | int | 否   | 每页条数，默认 `10` |


**成功响应**：

```json
{
  "code": 0,
  "data": {
    "records": [
      {
        "id": 1234567890,
        "account": "vip_user",
        "nickname": "VIP用户",
        "vipLevel": 1,
        "vipExpireTime": "2027-04-01T10:00:00"
      }
    ],
    "total": 50,
    "current": 1,
    "pageSize": 10
  },
  "message": "操作成功"
}
```

---

### 5.5 安全与审计模块

#### 5.5.1 登录日志查询（管理员）

**接口路径**：`GET /user/login/log`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**Query 参数**：


| 参数         | 类型   | 必填  | 说明           |
| ---------- | ---- | --- | ------------ |
| `userId`   | long | 否   | 按用户 ID 筛选    |
| `current`  | int  | 否   | 当前页码，默认 `1`  |
| `pageSize` | int  | 否   | 每页条数，默认 `10` |


**成功响应**：

```json
{
  "code": 0,
  "data": {
    "records": [
      {
        "id": 1,
        "userId": 1234567890,
        "ip": "192.168.1.1",
        "device": "Chrome / Windows",
        "loginTime": "2026-04-01T10:00:00",
        "status": 1
      }
    ],
    "total": 1000,
    "current": 1,
    "pageSize": 10
  },
  "message": "操作成功"
}
```

**说明**：

- 登录日志表 `user_login_log` 需要新建
- 用户登录成功后异步写入日志
- `status`：`1` 成功，`0` 失败

---

#### 5.5.2 导出用户数据（管理员）

**接口路径**：`GET /user/export`

**请求头**：`Cookie: SESSION=xxx`（需 admin 权限）

**Query 参数**：


| 参数       | 类型     | 必填  | 说明                              |
| -------- | ------ | --- | ------------------------------- |
| `role`   | string | 否   | 按角色筛选                           |
| `format` | string | 否   | 导出格式，`excel` 或 `csv`，默认 `excel` |


**响应**：`application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`（Excel）或 `text/csv`（CSV）

**说明**：建议使用 `EasyExcel` 或 `Apache POI` 实现。

---

## 六、数据库设计

### 6.1 用户信息表（已存在）

```sql
CREATE TABLE `user` (
    `id`              BIGINT UNSIGNED    NOT NULL AUTO_INCREMENT COMMENT '用户唯一标识（主键自增）',
    `account`         VARCHAR(50)        NOT NULL COMMENT '用户账号（唯一）',
    `password`        VARCHAR(100)       NOT NULL COMMENT '用户密码（加密存储）',
    `nickname`        VARCHAR(50)        DEFAULT NULL COMMENT '用户昵称',
    `phone`           CHAR(11)           DEFAULT NULL COMMENT '手机号（11位，唯一）',
    `email`           VARCHAR(100)       DEFAULT NULL COMMENT '邮箱（唯一）',
    `avatar`          VARCHAR(255)       DEFAULT NULL COMMENT '用户头像URL',
    `gender`          TINYINT UNSIGNED   DEFAULT '0' COMMENT '性别：0-未知 1-男 2-女',
    `status`          TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '账号状态：0-禁用 1-正常',
    `role`            VARCHAR(10)        NOT NULL DEFAULT 'USER' COMMENT '用户角色',

    `vip_open_time`   DATETIME           DEFAULT NULL COMMENT 'VIP开通时间（仅VIP用户有效）',
    `vip_expire_time` DATETIME           DEFAULT NULL COMMENT 'VIP过期时间（仅VIP用户有效）',
    `vip_level`       TINYINT UNSIGNED   DEFAULT NULL COMMENT 'VIP等级（仅VIP用户有效）',
    `is_delete`       TINYINT UNSIGNED   NOT NULL DEFAULT '0' COMMENT '逻辑删除：0-未删除 1-已删除',
    `create_time`     DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_account` (`account`),
    UNIQUE KEY `uk_phone` (`phone`),
    UNIQUE KEY `uk_email` (`email`),
    KEY `idx_role` (`role`),
    KEY `idx_is_delete` (`is_delete`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';
```

### 6.2 用户登录日志表（建议新建）

```sql
CREATE TABLE `user_login_log` (
    `id`          BIGINT UNSIGNED    NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT UNSIGNED    NOT NULL COMMENT '用户ID',
    `ip`          VARCHAR(50)        DEFAULT NULL COMMENT '登录IP',
    `device`      VARCHAR(100)       DEFAULT NULL COMMENT '登录设备',
    `login_time`  DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登录时间',
    `status`      TINYINT UNSIGNED   NOT NULL DEFAULT '1' COMMENT '登录状态：0-失败 1-成功',

    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_login_time` (`login_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户登录日志表';
```

### 6.3 用户操作审计表（建议新建）

```sql
CREATE TABLE `user_audit_log` (
    `id`           BIGINT UNSIGNED    NOT NULL AUTO_INCREMENT COMMENT '主键',
    `operator_id`  BIGINT UNSIGNED    NOT NULL COMMENT '操作人ID',
    `target_id`    BIGINT UNSIGNED    DEFAULT NULL COMMENT '被操作用户ID',
    `action`       VARCHAR(50)        NOT NULL COMMENT '操作类型',
    `detail`       TEXT               DEFAULT NULL COMMENT '操作详情',
    `ip`           VARCHAR(50)        DEFAULT NULL COMMENT '操作IP',
    `create_time`  DATETIME           NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',

    PRIMARY KEY (`id`),
    KEY `idx_operator_id` (`operator_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户操作审计日志表';
```

---

## 七、接口开发优先级建议


| 优先级    | 接口                                                   | 说明               |
| ------ | ---------------------------------------------------- | ---------------- |
| **P0** | `GET /user/list`                                     | 管理员分页查询，用户管理基础能力 |
| **P0** | `PUT /user/update` + `PUT /user/update/password`     | 用户端个人信息维护        |
| **P0** | `GET /user/detail`                                   | 完整用户详情展示         |
| **P1** | `POST /user/sendCode` + `POST /user/forget/password` | 验证码体系 + 找回密码     |
| **P1** | `PUT /user/status/{id}`                              | 管理员禁用/启用账号       |
| **P1** | `POST /user/avatar/upload`                           | 头像上传（需对接 OSS）    |
| **P1** | `GET /user/vip/status`                               | VIP 状态查询         |
| **P2** | `DELETE /user/delete`                                | 用户注销             |
| **P2** | `POST /user/phone/bind` + `POST /user/email/bind`    | 绑定手机号/邮箱         |
| **P2** | `PUT /user/vip/renew` + `PUT /user/vip/close`        | VIP 管理           |
| **P3** | OAuth2 第三方登录                                         | 微信/GitHub 登录     |
| **P3** | `GET /user/login/log` + `GET /user/export`           | 日志与导出            |


---

## 八、技术栈补充建议


| 类别       | 技术                    | 用途                                   |
| -------- | --------------------- | ------------------------------------ |
| **会话存储** | Redis + Redisson      | 替代 HttpSession，支持集群部署、Token 管理、验证码存储 |
| **安全框架** | Spring Security + JWT | 替代手写拦截器，支持方法级安全注解                    |
| **文件存储** | 阿里云 OSS / MinIO       | 用户头像、文件上传存储                          |
| **异步消息** | RabbitMQ / Kafka      | 异步发送邮件/短信、解耦支付回调                     |
| **定时任务** | XXL-Job / Spring Task | VIP 过期检查、登录日志统计                      |
| **接口限流** | Sentinel / Bucket4j   | 防止暴力请求和接口刷量                          |
| **搜索**   | Elasticsearch         | 用户量增长后支持全文搜索                         |
| **数据导出** | EasyExcel             | 用户数据导出为 Excel                        |


