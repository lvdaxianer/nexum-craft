# Spring Boot 与 Nexum Runtime 交互协议

## 目标

Nexum Craft 的业务事实由 Spring Boot/PostgreSQL 管理，会话、消息、事件、执行状态和幂等记录由 `nexum-runtime` 使用同一 PostgreSQL 集群中的 Runtime 表管理。浏览器只访问 Spring Boot，永远不持有 Runtime token，也不能调用 Runtime 管理接口。

当前协议版本：`nexum.runtime.v1`。

## 启动与边界

`nexum-runtime` 是独立的 Bun 服务。它启动时必须具备 Bun `>= 1.4.4`、`NEXUM_AUTH_TOKEN`、`NEXUM_PORT` 和 `NEXUM_DATABASE_URL`；Runtime 会在监听业务端口前完成 PostgreSQL 连接检查和 Nexum schema migration。

模型变量可以作为启动引导配置，也可以全部省略。省略时 Runtime 先启动为 `pending-spring-sync`，由 Spring 在创建项目会话前通过受控模型同步接口写入模型配置；模型配置不再以浏览器或 Runtime 环境变量作为业务事实源。

Spring 与 Runtime 的地址和 token 只通过服务端配置传递。Backend 启动时要求
`NEXUM_BRIDGE_TOKEN` 非空；Runtime 启动时要求 `NEXUM_AUTH_TOKEN` 非空，两个变量必须使用同一个值：

```text
NEXUM_BRIDGE_URL=http://127.0.0.1:4317
NEXUM_BRIDGE_TOKEN=<与 NEXUM_AUTH_TOKEN 相同的服务端密钥>
```

缺失或仅包含空白的 `NEXUM_BRIDGE_TOKEN` 会导致 Spring 配置绑定失败，Backend 不会进入可服务状态；
不要通过浏览器、仓库文件或日志传递真实 token。

启动成功后，Runtime 提供 `/health/live`、`/health/ready` 和 `/api/nexum/capabilities`。Spring 启动探针或运维脚本必须先检查 ready，再允许项目初始化进入会话绑定阶段。收到 SIGINT/SIGTERM 时，Runtime 先停止接收请求，再关闭 PostgreSQL 连接池和 Runtime 资源。

## 创建项目到创建会话

1. 浏览器提交 `POST /api/v1/projects/provision`，必须携带文本模型 ID、多模态模型 ID 和幂等键。
2. Spring 校验平台根目录、模型类型/启用状态和项目初始化幂等键，并创建项目、首个工作区及固定目录。
3. Spring 使用工作区 ID 计算物理目录，不接受浏览器提交的物理路径。
4. Spring 将两个模型的非敏感配置和解密后的 API Key 通过服务端 HTTP `PUT /api/experimental/nexum/models` 同步给 Runtime；API Key 不写日志、不返回浏览器。
5. Spring 将文本模型设为 Runtime 默认模型：`PUT /api/experimental/nexum/models/{modelId}/default`。
6. Spring 调用 `POST /api/nexum/session` 创建或恢复会话，Runtime 返回 `data.id`。
7. Spring 在 PostgreSQL 保存 `SessionBinding(sessionId, modelSnapshot, lastEventSequence)`，再返回 `status=READY` 和 `sessionRoute`。
8. 失败时项目初始化保留检查点和幂等键；浏览器用原幂等键重试，服务端只补偿未完成的会话绑定，不重复创建项目和工作区。

Runtime 的会话创建请求：

```http
POST /api/nexum/session
Authorization: Bearer <runtime-token>
Content-Type: application/json

{
  "directory": "/data/nexum/12/34",
  "name": "长期问答会话",
  "mode": "build",
  "systemPrompt": "<服务端从 classpath TXT 模板渲染的工作区内置规则>"
}
```

`systemPrompt` 只能由 Spring 服务端生成：其中包含当前工作区名称、ID、服务端工作区地址、项目类型、场景和固定目录策略。用户自定义会话提示词若存在，只能由服务端追加到内置规则之后，不能替换或降低内置规则优先级；浏览器不得传入物理路径或系统提示词。

Runtime 返回的 `data.id` 是平台后续访问会话的唯一标识。当前稳定路径是 `/api/nexum/session`；`/api/experimental/nexum/session` 不属于创建会话协议。

## 浏览器会话访问

浏览器访问：

```text
/api/v1/workspaces/{workspaceId}/session/nexum/api/nexum/session/{sessionId}/...
```

Spring 根据工作区绑定校验 session ID 和允许的路径，再注入 Runtime token 转发。允许的能力包括历史消息、发送消息、取消、继续、恢复信息、权限/问题交互和 SSE 事件流。Runtime 管理端点、模型注册表和 token 不对浏览器开放。

前端 Nexum client 和 ChatSurface adapter 使用当前浏览器 origin 将上述 bridge 路径解析为绝对 HTTP(S) URL，再发起普通请求和 SSE 订阅；不得把相对路径直接作为 Nexum `baseUrl`，否则事件流初始化会触发 `Invalid URL`。

## SSE 恢复

- Runtime 事件带单调递增 `sequence`，并发送心跳。
- Spring 持久化工作区绑定的最大已观察序号。
- 浏览器重连时携带 `afterSequence` 或 `Last-Event-ID`。
- Runtime 从 PostgreSQL 重新读取消息/事件并只发送游标之后的事件。
- 页面刷新、断线、换设备、Spring 重启或 Runtime 重启都通过数据库绑定和 PostgreSQL 会话恢复，不创建第二个主会话。
- 当已绑定 Session 在 Runtime 持久化边界中缺失时，Spring 兼容新版 `404 NEXUM_SESSION_NOT_FOUND` 和旧版 `PUT` 更新返回的 `500 NEXUM_SESSION_UPDATE_FAILED`，并进入替代 Session 恢复流程；其它 Runtime 更新错误不触发重建。

## 错误与安全

Spring 对外统一返回 `ApiErrorResponse` 和 `traceId`。Runtime 不可达、健康检查失败、协议响应缺少 `data.id` 时统一映射为 `DELIVERY_NEXUM_UNAVAILABLE`；Runtime 的原始 token、API Key、请求正文和响应正文不得写入日志。

所有 Spring 写操作都应携带 `Idempotency-Key`。项目初始化、交付 round、制品生成和审核会把幂等索引落到 PostgreSQL；相同键和相同请求只返回原资源，键对应不同请求返回 `IDEMPOTENCY_CONFLICT`。Runtime 消息发送使用 Nexum-AI 1.0.1 自身的消息幂等契约。
