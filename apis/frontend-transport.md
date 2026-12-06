# 前端 API Transport 契约

## 1. 分层约束

前端页面和 Pinia store 只依赖 `ApiClient` 与业务 API 方法，不直接依赖
`fetch` 或 Mock handler。业务 API 使用 `/auth/login`、`/projects` 等相对路径，
由 transport 统一决定请求到 Mock 还是 Spring Boot。

```text
页面 / Pinia Store
        ↓
业务 API（frontend/src/modules/*/api.ts）
        ↓
ApiClient（认证头、401 刷新重试）
        ↓
HttpApiTransport 或 mockApiTransport
```

当前实现入口：

| 文件 | 职责 |
| --- | --- |
| `frontend/src/api/index.ts` | 按 `VITE_API_MODE` 选择 transport |
| `frontend/src/api/client.ts` | 统一请求方法、内存 Access Token、401 单次重试和并发刷新合并 |
| `frontend/src/api/http-transport.ts` | 拼接 API 前缀、序列化 JSON、携带 Cookie、解析错误 |
| `frontend/src/api/mock-api.ts` | 原型阶段的本地 Mock transport |
| `frontend/src/modules/auth/api.ts` | 验证码、登录、刷新、当前身份和退出 API |
| `frontend/src/modules/auth/stores/auth.store.ts` | 会话状态、启动恢复和本地清理 |

通用 JSON 外层结构、分页/空值约定和非 JSON 例外见 [REST API 统一响应契约](./response-contract.md)。

## 2. 环境变量

环境变量模板位于仓库根目录 `.env.example`。前端 Vite 只暴露以 `VITE_` 开头
的变量；后端数据库、认证和工作区变量由 Spring Boot 读取。

| 变量 | 示例 | 说明 |
| --- | --- | --- |
| `VITE_API_MODE` | `mock` / `http` | `mock` 使用本地 handler；`http` 使用真实 HTTP transport。开发模式未设置时默认为 `http`，测试模式默认为 `mock` |
| `VITE_API_BASE_URL` | `/api/v1` | HTTP 模式的 API 前缀，可填写同源路径或完整后端 URL；默认 `/api/v1` |
| `VITE_DEV_API_ORIGIN` | `http://localhost:8080` | Vite 开发服务器 `/api` 代理的 Spring Boot 地址，不参与生产构建 |

### 2.1 Mock 模式

```dotenv
VITE_API_MODE=mock
VITE_API_BASE_URL=/api/v1
```

Mock 模式用于页面原型和单元测试，需要显式设置 `VITE_API_MODE=mock`。演示用户摘要只保存在浏览器本地存储，
这不是生产认证方式；Mock Token 不能用于真实后端。

### 2.2 HTTP 模式

同源部署时推荐：

```dotenv
VITE_API_MODE=http
VITE_API_BASE_URL=/api/v1
VITE_DEV_API_ORIGIN=http://localhost:8080
```

前后端分离部署时可以填写完整地址，例如：

```dotenv
VITE_API_MODE=http
VITE_API_BASE_URL=https://api.example.internal/api/v1
```

跨域部署必须同时配置后端 CORS、允许携带凭证，并将 Refresh Cookie 的
`Secure`、`SameSite` 和域策略配置为符合部署拓扑的值。不要把 Refresh Token
写入任何 `VITE_` 变量、LocalStorage、SessionStorage 或前端日志。

## 3. HTTP 请求行为

`HttpApiTransport` 对每个请求执行以下约定：

- 将相对业务路径拼接到 `VITE_API_BASE_URL`；查询参数使用 URL 编码。
- JSON body 使用 `Content-Type: application/json`，响应接受 JSON。
- 始终使用 `credentials: "include"`，使浏览器自动发送和接收 HttpOnly Refresh Cookie。
- `ApiClient` 只在内存中保存 Access Token，并为普通请求注入
  `Authorization: Bearer <ACCESS_TOKEN>`。
- 登录、验证码和刷新请求显式跳过 Access Token 与自动刷新；退出请求跳过自动刷新，
  但会携带当前 Access Token。
- `204 No Content` 返回 `undefined`，不强行解析空响应体。

成功 JSON 响应由后端返回 `{ code: "OK", message: "操作成功", data }`。`HttpApiTransport` 和 `mockApiTransport` 在同一 transport 边界解包一次，业务 API 只声明并返回 `data` 的 TypeScript 类型；业务模块不得再次访问 `.data`。空集合保持 `[]`，`data: null` 保持 `null`。

业务模块不得重复拼接 `/api/v1`，也不得自行读取 Refresh Cookie。

## 4. 认证生命周期

### 4.1 登录

1. 登录页调用 `GET /auth/captcha`，展示 `imageData` 并保存 `captchaId`。
2. 提交用户名、密码、`captchaId`、`captchaCode` 和 `rememberMe` 到 `POST /auth/login`。
3. `rememberMe=false` 时后端通过 JSON 返回短期 Access Token，并设置浏览器会话 Refresh Cookie；`rememberMe=true` 时设置默认 7 天的持久化 Refresh Cookie。
4. Pinia store 将 Access Token 写入 `ApiClient` 内存，将用户摘要写入状态；HTTP 模式不写入本地存储。

完整字段和错误码以 [认证 REST API](./auth.md) 为准。

### 4.2 启动恢复

进入受保护路由前，路由守卫只执行一次会话初始化：

1. HTTP 模式调用 `POST /auth/refresh`，浏览器自动携带 Refresh Cookie。
2. 刷新成功后轮换 Cookie、沿用原会话的记住我策略，并更新内存 Access Token 和用户摘要。
3. 没有有效 Cookie 或刷新失败时清理内存状态并跳转登录页，不把刷新失败当作未捕获异常。
4. Mock 模式只恢复 Mock 演示用户，避免向不存在的后端发起刷新请求。

### 4.3 401 单次刷新重试

受保护请求收到 `401` 时，`ApiClient` 会共享同一个刷新 Promise：

```text
业务请求 ──401──> POST /auth/refresh ──成功──> 更新 Access Token ──> 原请求重试一次
                      │
                      └─失败──> 清理会话，原请求返回 401
```

同一时间的多个 401 只触发一次刷新；刷新请求本身、登录、验证码和退出请求不允许递归刷新。
原请求最多重试一次，避免失效会话形成无限循环。

### 4.4 退出

退出按钮调用 `POST /auth/logout`，服务端撤销会话并清理 Refresh Cookie。无论网络请求
成功或失败，前端都会清理内存 Access Token、Pinia 用户状态和 Mock 本地存储，并返回登录页。

## 5. 错误映射

后端错误响应按 `{ errorCode, message, traceId, details }` 解析为：

```ts
new ApiError(response.status, errorCode, message)
```

当前 transport 保留稳定的 HTTP 状态、错误码和用户提示；`traceId` 由后续诊断上下文
扩展时传递，不得把密码、Access Token、Refresh Token 或完整 Authorization 头写入日志。

常见前端恢复策略：

| 错误 | 页面行为 |
| --- | --- |
| `CAPTCHA_INVALID` | 提示验证码错误并自动获取新验证码 |
| `AUTHENTICATION_FAILED` | 保留表单，提示账号或密码错误 |
| `SESSION_INVALID` | 自动刷新失败后清理会话；后续受保护路由导航时返回登录页 |
| `RATE_LIMITED` | 提示稍后重试，避免自动重放登录 |

## 6. 本地验证

```bash
cd frontend
npm ci
npm run test:unit
npm run typecheck
npm run build
```

真实接口联调前，确认 `VITE_API_MODE=http`、Vite 代理目标和后端已启动，
并检查浏览器 Network 面板中请求带有 Cookie、普通请求带有 Bearer Access Token，
同时确认 Refresh Token 从未出现在响应 JSON 或前端存储中。

### 6.1 启动真实认证联调

8080 已被其他服务占用时，可以使用 18080 启动 Nexum Craft 后端：

```bash
cd backend
SPRING_PROFILES_ACTIVE=test \
NEXUM_AUTH_ADMIN_USERNAME=admin \
NEXUM_AUTH_ADMIN_PASSWORD='NexumDemo#2026!' \
mvn -q spring-boot:run \
  -Dspring-boot.run.profiles=test \
  -Dspring-boot.run.useTestClasspath=true \
  -Dspring-boot.run.arguments='--server.port=18080'
```

`test` profile 使用 H2 和 Flyway；`useTestClasspath` 用于加载测试作用域的 H2 驱动，
不代表生产包需要 H2。另开终端启动前端：

```bash
cd frontend
VITE_API_MODE=http \
VITE_API_BASE_URL=/api/v1 \
VITE_DEV_API_ORIGIN=http://localhost:18080 \
npm run dev
```

启动后检查 `http://localhost:18080/actuator/health` 返回 `200`，再访问
`http://localhost:11112/login`。开发模式下 `/api` 由 Vite 代理到配置的后端地址。

### 6.2 Mock 原型验证

需要只验证前端原型时显式使用 Mock：

```bash
cd frontend
VITE_API_MODE=mock npm run test:unit
```
