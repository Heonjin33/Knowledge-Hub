# 用户模块 API 接口文档（前端版）

> 基础地址：`http://localhost:8123/api`
> 
> 所有请求的 `Content-Type` 均为 `application/json`
> 
> 响应结构统一为 `{ "code": 0, "data": {...}, "message": "ok" }`，成功时 `code = 0`，失败时 `code` 为错误码，详见各接口说明。

---

## 通用说明

### 响应结构

| 字段 | 类型 | 说明 |
|------|------|------|
| `code` | int | 状态码，`0` 表示成功，非 `0` 表示失败 |
| `data` | object/null | 返回数据，失败时为 `null` |
| `message` | string | 状态描述，失败时为具体错误信息 |

### 统一错误码

| code | 说明 |
|------|------|
| 0 | 成功 |
| 40000 | 请求参数错误 |
| 40100 | 未登录（需要先登录） |
| 40101 | 无权限（需要更高权限） |
| 40010 | 邮箱格式错误 |
| 40011 | 该邮箱已被注册 |
| 40012 | 该邮箱未注册 |
| 40013 | 验证码发送过于频繁，请 60 秒后再试 |
| 40014 | 验证码已过期，请重新获取 |
| 40015 | 验证码错误 |
| 40016 | 验证码已被使用 |
| 50010 | 邮件发送失败，请稍后重试 |

### 登录状态说明

除「注册」和「账号密码登录 / 邮箱验证码登录」外，以下接口均要求用户已登录：

- 获取当前登录用户
- 获取个人完整信息
- 用户注销
- 修改个人信息
- 修改密码

登录成功后，后端通过 **Session + Redis** 维持登录状态，前端需在请求中携带对应 Cookie（浏览器自动处理）。

---

## 一、用户注册

### `POST /user/register`

用户注册，需要先获取邮箱验证码（见「发送验证码」接口，`type = register`）。

#### 请求参数

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `userAccount` | string | 是 | 用户账号，最少 4 个字符，不可重复 |
| `userPassword` | string | 是 | 密码，最少 6 位，**必须同时包含数字、大写字母、小写字母、特殊符号中的至少 3 种** |
| `checkPassword` | string | 是 | 确认密码，需与 `userPassword` 完全一致 |
| `email` | string | 是 | 邮箱地址 |
| `code` | string | 是 | 邮箱验证码（6 位数字） |

#### 请求示例

```json
{
  "userAccount": "testuser",
  "userPassword": "Test123!",
  "checkPassword": "Test123!",
  "email": "test@example.com",
  "code": "123456"
}
```

#### 响应示例

```json
{
  "code": 0,
  "data": 1234567890,
  "message": "ok"
}
```

`data` 为新注册用户的 `id`。

#### 常见报错

- `40000` — 用户名或密码为空 / 用户名过短 / 密码过短 / 两次密码不一致
- `40011` — 该邮箱已被注册
- `40014` — 验证码已过期
- `40015` — 验证码错误

---

## 二、用户登录

### 方式一：账号 + 密码登录

#### `POST /user/loginByAccount`

#### 请求参数

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `userAccount` | string | 是 | 用户账号 |
| `userPassword` | string | 是 | 密码 |

#### 请求示例

```json
{
  "userAccount": "testuser",
  "userPassword": "Test123!"
}
```

#### 响应示例

```json
{
  "code": 0,
  "data": {
    "id": 1234567890,
    "account": "testuser",
    "nickname": "知友38492",
    "avatar": null,
    "role": "user",
    "emailVerified": 1,
    "createTime": "2025-04-20T10:00:00",
    "updateTime": "2025-04-20T10:00:00"
  },
  "message": "ok"
}
```

登录成功后，`data` 中的 `id`、`account`、`nickname`、`role` 等字段即为当前登录用户信息，请妥善保存到前端 Store（如 Pinia/Vuex）备用。

#### 常见报错

- `40000` — 用户名或密码错误（后端不区分具体是哪个字段错误）

---

### 方式二：邮箱 + 验证码登录

#### `POST /user/loginByEmail`

用户通过邮箱和验证码登录（无需密码）。需要先获取邮箱验证码（见「发送验证码」接口，`type = login`）。

#### 请求参数

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `email` | string | 是 | 邮箱地址 |
| `code` | string | 是 | 邮箱验证码（6 位数字） |

#### 请求示例

```json
{
  "email": "test@example.com",
  "code": "123456"
}
```

#### 响应示例

同「账号密码登录」。

#### 常见报错

- `40012` — 该邮箱未注册（系统中没有这个邮箱的账号）
- `40014` — 验证码已过期
- `40015` — 验证码错误

> **注意**：`login` 类型的验证码只能使用一次，验证成功后立即失效。

---

## 三、发送邮箱验证码

### `POST /email/sendCode`

> ⚠️ **前端工程师须知**：
> - `type` 由前端根据用户当前所在页面自动填写，**无需也不应让用户选择**。
> - 验证码有效期为 **10 分钟**，过期后需重新获取。
> - 同一邮箱同一类型验证码，**60 秒内只能发送一次**，频繁点击会返回错误 `40013`。
> - 验证码为 6 位纯数字。

#### 请求参数

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `email` | string | 是 | 目标邮箱地址 |
| `type` | string | 是 | 验证码场景类型，由前端根据页面自动填写，可选值见下方 |

#### `type` 可选值及对应页面

| type | 使用场景 | 前端行为说明 |
|------|---------|------------|
| `register` | 注册页面 | 邮箱不能已被注册，否则返回 `40011` |
| `login` | 邮箱登录页面 | 邮箱必须在系统中已存在，否则返回 `40012` |
| `changePassword` | 修改密码页面 | 邮箱必须在系统中已存在（作为身份确认） |
| `bind` | 绑定邮箱页面 | 预留场景 |

#### 请求示例

```json
{
  "email": "test@example.com",
  "type": "register"
}
```

#### 响应示例

```json
{
  "code": 0,
  "data": true,
  "message": "ok"
}
```

#### 常见报错

- `40010` — 邮箱格式错误
- `40011` — 该邮箱已被注册（`type = register` 时）
- `40012` — 该邮箱未注册（`type = login` / `changePassword` 时）
- `40013` — 验证码发送过于频繁，请 60 秒后再试

---

## 四、获取当前登录用户

### `GET /user/get/login`

> ⚠️ **前端工程师须知**：
> - 此接口要求用户已登录，未登录返回 `40100`。
> - 建议在应用初始化（如路由守卫、App.vue）时调用此接口检查登录状态，并将用户信息存入 Store。

#### 请求头

需要携带登录后的 Cookie（浏览器自动发送，无需手动处理）。

#### 响应示例

```json
{
  "code": 0,
  "data": {
    "id": 1234567890,
    "account": "testuser",
    "nickname": "知友38492",
    "avatar": null,
    "role": "user",
    "emailVerified": 1,
    "createTime": "2025-04-20T10:00:00",
    "updateTime": "2025-04-20T10:00:00"
  },
  "message": "ok"
}
```

字段说明：

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | long | 用户唯一 ID |
| `account` | string | 账号 |
| `nickname` | string | 昵称 |
| `avatar` | string/null | 头像 URL |
| `role` | string | 角色，`user` = 普通用户，`admin` = 管理员 |
| `emailVerified` | int | 邮箱是否已验证，`0` = 未验证，`1` = 已验证 |
| `createTime` | string | 注册时间 |
| `updateTime` | string | 信息更新时间 |

---

## 五、获取个人完整信息（修改页面回填）

### `GET /user/get`

> ⚠️ **前端工程师须知**：
> - 此接口要求用户已登录。
> - 返回的信息比 `/user/get/login` 更完整，包含账号、邮箱、手机号、性别、VIP 信息等，用于个人信息修改页面的数据回填。

#### 请求头

需要携带登录后的 Cookie。

#### 响应示例

```json
{
  "code": 0,
  "data": {
    "account": "testuser",
    "nickname": "知友38492",
    "phone": "13800138000",
    "email": "test@example.com",
    "avatar": null,
    "gender": 1,
    "role": "user",
    "vip_open_time": "2025-04-01T00:00:00",
    "vip_expire_time": "2025-05-01T00:00:00",
    "vip_level": 1
  },
  "message": "ok"
}
```

字段说明：

| 字段 | 类型 | 说明 |
|------|------|------|
| `account` | string | 用户账号（唯一，不可修改） |
| `nickname` | string | 昵称 |
| `phone` | string/null | 手机号，11 位 |
| `email` | string | 邮箱 |
| `avatar` | string/null | 头像 URL |
| `gender` | int | 性别：`0` = 未知，`1` = 男，`2` = 女 |
| `role` | string | 角色 |
| `vip_open_time` | string/null | VIP 开通时间 |
| `vip_expire_time` | string/null | VIP 过期时间 |
| `vip_level` | int/null | VIP 等级 |

---

## 六、修改个人信息

### `PUT /user/update`

> ⚠️ **前端工程师须知**：
> - 此接口要求用户已登录。
> - **只传需要修改的字段**，后端会对空字段进行忽略（不会将空值写入数据库）。
> - 手机号格式必须为 `1` 开头 + 11 位数字，且不能与其他用户重复。
> - 性别只能为 `0`、`1`、`2`，传其他值报错。
> - 修改手机号时，后端会检查是否已被其他用户占用。

#### 请求头

需要携带登录后的 Cookie。

#### 请求参数

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `nickname` | string | 否 | 昵称 |
| `phone` | string | 否 | 手机号，11 位数字，`1` 开头 |
| `avatar` | string | 否 | 头像 URL |
| `gender` | int | 否 | 性别：`0` = 未知，`1` = 男，`2` = 女 |

#### 请求示例

```json
{
  "nickname": "新昵称",
  "phone": "13800138000",
  "gender": 1
}
```

#### 响应示例

返回更新后的完整个人信息（与 `/user/get` 格式一致）。

#### 常见报错

- `40000` — 手机号格式不正确 / 性别参数不合法 / 该手机号已被其他用户绑定

---

## 七、修改密码

### `PUT /user/update/password`

> ⚠️ **前端工程师须知**：
> - 此接口要求用户已登录。
> - 验证码通过「发送验证码」接口获取，`type = changePassword`，验证码发送到用户**当前绑定的邮箱**（系统从 Session 中获取用户邮箱，无需前端传）。
> - 新密码要求同注册：**至少 6 位，同时包含数字、大写字母、小写字母、特殊符号中的至少 3 种**。
> - 修改成功后 Session 不变，用户无需重新登录。

#### 请求头

需要携带登录后的 Cookie。

#### 请求参数

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `oldPassword` | string | 是 | 旧密码（明文） |
| `newPassword` | string | 是 | 新密码 |
| `confirmNewPassword` | string | 是 | 确认新密码，需与 `newPassword` 一致 |
| `code` | string | 是 | 邮箱验证码（6 位数字，发往用户绑定的邮箱） |

#### 请求示例

```json
{
  "oldPassword": "OldPass1!",
  "newPassword": "NewPass2@",
  "confirmNewPassword": "NewPass2@",
  "code": "123456"
}
```

#### 响应示例

```json
{
  "code": 0,
  "data": true,
  "message": "ok"
}
```

#### 常见报错

- `40000` — 请完整填写所有字段 / 旧密码错误 / 两次密码不一致 / 密码过短 / 密码强度不足
- `40014` — 验证码已过期
- `40015` — 验证码错误

---

## 八、用户注销

### `POST /user/logout`

> ⚠️ **前端工程师须知**：
> - 此接口要求用户已登录。
> - 注销成功后，后端会清除 Session，前端需同时清除本地存储的登录信息（如 Pinia/Vuex 中的用户数据、localStorage 等）并跳转至登录页。

#### 请求头

需要携带登录后的 Cookie。

#### 响应示例

```json
{
  "code": 0,
  "data": true,
  "message": "ok"
}
```

---

## 九、头像上传（补充）

如果系统支持头像上传，请参考 `FileUploadController`，通常流程为：

1. 前端调用上传接口，提交图片文件（`multipart/form-data`）
2. 后端返回图片 URL
3. 前端将 URL 填入「修改个人信息」接口的 `avatar` 字段

> 具体接口路径和参数请查看后端 `FileUploadController` 的实现。

---

## 十、附录：前端登录状态管理建议

### 路由守卫示例（伪代码）

```js
// 路由守卫：需要登录的页面
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('user') // 或从 Pinia 获取
  if (to.meta.needLogin && !token) {
    Message.error('请先登录')
    router.push('/login')
  } else {
    next()
  }
})
```

### 登录成功后建议做的事

1. 将 `/user/get/login` 返回的用户信息存入 Pinia / Vuex / localStorage
2. 重定向至首页或上一页
3. 更新导航栏的用户头像和昵称显示

### 注销后建议做的事

1. 调用 `/user/logout`
2. 清除本地所有登录相关信息
3. 跳转至登录页面
4. 可选择性清空路由历史（防止通过浏览器后退回到已注销状态）

---

## 十一、附录：验证码使用注意事项

| 场景 | 发送验证码接口 `type` | 验证码有效期 | 发送间隔 | 是否需要登录 |
|------|---------------------|------------|---------|------------|
| 注册 | `register` | 10 分钟 | 60 秒 | 否 |
| 邮箱登录 | `login` | 10 分钟 | 60 秒 | 否 |
| 修改密码 | `changePassword` | 10 分钟 | 60 秒 | 是 |
| 绑定邮箱 | `bind` | 10 分钟 | 60 秒 | 是 |

> **验证码只能用一次**，验证成功后立即标记为已使用。
> **验证码只能匹配对应的 type**，用 `register` 的验证码无法用于 `login`。
