# Nexum Craft Runtime

独立 Bun 服务承载 Nexum Runtime 和 Chat Protocol。PostgreSQL 保存 Nexum session、message、event、execution 和幂等记录；交付轮次、审核、执行证据仍由 Spring/PostgreSQL 的业务表保存。

## 启动

```bash
cd nexum-runtime
npm ci
npm ls nexum-ai --depth=0

export NEXUM_MODEL_ID=poc-model
export NEXUM_MODEL_BASE_URL=https://api.example.com/v1
export NEXUM_MODEL_NAME=your-model
export NEXUM_MODEL_API_KEY=your-key
export NEXUM_AUTH_TOKEN=local-poc-token
export NEXUM_PLATFORM_ID=company-demo
export NEXUM_PLATFORM_API_URL=http://127.0.0.1:8080
export NEXUM_PORT=4317
export NEXUM_DATABASE_URL=postgresql://nexum_craft:CHANGE_ME@127.0.0.1:5432/nexum_craft
export NEXUM_PLATFORM_DATABASE_URL=jdbc:postgresql://127.0.0.1:5432/nexum_craft
bun run start
```

Runtime 工厂会先用 `createOpenAICompatibleModelPort` 绑定引导模型，再调用 `createLocalRuntime({ model, persistence })`。也可以省略三个 `NEXUM_MODEL_*` 引导变量，让 Spring Boot 在创建项目会话前通过模型同步接口写入模型配置。服务监听 `NEXUM_HOST`（默认 `127.0.0.1`），`NEXUM_PORT`、`NEXUM_DATABASE_URL`、`NEXUM_PLATFORM_ID` 和 `NEXUM_PLATFORM_API_URL` 必填；Runtime 启动时从受保护的 active-config 接口按 revision 同步审核通过的全局 MCP，单个 MCP 连接失败不会替换 last-known-good 集合。平台 API 地址和平台 ID 只由服务端环境注入，不能由模型传入。若提供 `NEXUM_PLATFORM_DATABASE_URL`，Runtime 会在监听端口前校验两者的主机、端口和数据库名一致。推荐使用仓库根目录的 `./scripts/start-local-runtime.sh`，它会默认指向本地 Spring API 并传入 Spring 数据库 URL。数据库连接池和超时可通过 `NEXUM_DB_MAX_CONNECTIONS`、`NEXUM_DB_CONNECT_TIMEOUT_MS`、`NEXUM_DB_QUERY_TIMEOUT_MS`、`NEXUM_DB_TRANSACTION_TIMEOUT_MS`、`NEXUM_DB_CLOSE_TIMEOUT_MS` 调整。浏览器不应直接访问这个端口；由 Spring bridge 代为转发并注入 Runtime token。

Spring 与 Runtime 的交互协议见 [`docs/nexum-runtime-springboot-protocol.md`](../docs/nexum-runtime-springboot-protocol.md)。模型配置同步使用服务端专用的 `PUT /api/experimental/nexum/models` 和 `PUT /api/experimental/nexum/models/{id}/default`，不向浏览器暴露。

运行时要求 Bun `>=1.4.4`。启动会校验模型变量、Runtime token、端口范围、PostgreSQL 连接和 Nexum schema migration；数据库不可用或配置错误会在监听业务端口前快速失败。Runtime 只管理自己的 `nexum_*` 表，不写入 Spring Boot 业务表。

当前安装包为 `nexum-ai@1.4.0`，要求 Bun `>=1.4.4`。Runtime 同时注册本地 Token Usage Plugin 与内置 `requirement-orchestration` Plugin，并显式启用需求编排自动 Loop：复杂需求先分析，简单需求直接进入 Coding Loop。Token 用量 Plugin 通过 `run.usage` Hook 向 Spring 内部端点发送事件；启用统计时配置 `NEXUM_USAGE_SINK_URL`、`NEXUM_USAGE_SINK_TOKEN`，可选配置 `NEXUM_USAGE_SINK_TIMEOUT_MS`。

### Goal 权限与业务验收

- 目标模式权限 Broker 在 `evaluate` 与 `activateGoalMode` 两条路径均先执行显式 `deny` 策略：激活目标模式时存量 pending 请求中只有未命中 `deny` 的请求以 `allow_once` 结算，其余以 `deny` 结算；并发已结算的 `not_found` 回复按幂等成功处理。1.4.0 的全局完全访问规则（`action="*"`, `resource="*"`）会直接放行危险工具与工作区外请求，但显式 `deny` 仍优先。
- 要求存在未完成 Goal 时必须配置 `goalVerifier`。本服务在 `runtime-factory.ts` 为两个 `createLocalRuntime` 分支注入 `createDeliveryGoalVerifier`：每次验收按当前默认模型配置动态解析模型端口（兼容 Spring 启动后同步或切换模型），仅用非 system 最近 24 条截断消息与成功条件做单次 JSON 验收；模型调用超时（默认 60s）或 JSON 非法时返回 `incomplete` 且 `recoverable: true`；调用方主动取消时原样抛出异常。
- 1.4.0 引入持久化 GoalRun 与 Goal 监督器：验收未通过或可恢复异常会发出 `session.recovery.pending` 并自动续跑（`run.settled` 可能为 `recovery_waiting` 或伴随瞬态 `run.failed`/`run.timeout`，且均不表示最终失败）。前端监控 Hub、完成通知与交付物生成通过 `frontend/src/utils/nexum-recovery-events.ts` 识别这类非最终恢复信号；不可恢复的监督失败（`reason="unrecoverable_failure"`）仍按真实失败收口。
- 1.4.0 的 Browser Runtime 双模式与浏览器 Adapter 为显式 opt-in，本服务未传入 `browser` 配置，不会创建 Browser Session 或额外 MCP 连接；ChatSurface 任务进度看板使用现有 `/state` 与 SSE 通道（含 `orchestration.task.updated`），Spring 会话代理白名单无需新增路径。

## 附件解析与附件磁盘缓存

- 默认工作区基础工具为 `read`、`write`、`delete`、`list`、`search`（受 Session 工作目录与权限策略约束），旧 `edit` 仅保留兼容别名。
- 小 CSV（不超过 64 KiB 且估算不超过 8,000 Token）由 ChatSurface 解析成表格文本内联；大 CSV 走 `/api/experimental/nexum/session/{id}/attachments` 分块资源上传，服务端在 `complete` 后自动解析为 20 行有界样本索引并置为 `ready`。Prompt 只携带附件引用，模型按需通过内置 `attachment_search` / `attachment_read` 检索读取。
- 本服务把外部创建的 `runtime` 传给 `startNexumServer` 时，上游不会自动把 HTTP 层的附件存储注入 Runtime 工具目录；`server.ts` 通过本机回环 HTTP（`createLoopbackAttachmentResources`）把同一个附件存储接给 `attachmentResources` 与内置工具。Function Calling 的 `csv_inspect`/`csv_query` 等 `csv_*` Resolver 组默认不挂载。
- 附件文件落盘根目录按 `NEXUM_ATTACHMENT_ROOT` → `${NEXUM_RUNTIME_ROOT}/attachments` → `~/.nexum/attachments` 顺序解析；单资源与分块上限默认 100 MiB / 8 MiB，可用 `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES`、`NEXUM_ATTACHMENT_MAX_CHUNK_BYTES` 调整。`server.ts` 将 `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` 显式映射到 1.3.0 的单文件上限参数 `attachmentMaxFileBytes`（未配置时上游默认 100 MiB，批量上限 `attachmentMaxBatchBytes` 默认 256 MiB），浏览器可通过桥接只读接口 `GET /api/experimental/nexum/attachment-limits` 读取实际上限。
- 上游附件存储默认 TTL 为 24 小时，过期在读取时把 manifest 标记为 `expired`。运维可通过 `NEXUM_ATTACHMENT_ROOT` 固定附件存放位置并纳入磁盘清理/容量管理。
- 平台 Bridge 会透传分块上传所需的 `Idempotency-Key` 和 `x-chunk-sha256` 请求头，保证重试幂等与分块完整性校验。

## 升级依赖与 node_modules 缓存

升级或排查 `nexum-ai` 兼容性时，在 `frontend` 和 `nexum-runtime` 分别执行 `npm ci`：`npm ci` 会清空整个 `node_modules`（包括 `frontend/node_modules/.vite`、`.vite-temp` 预打包缓存和旧版本残留）并按 `package-lock.json` 重装。Runtime 启动前必须执行 `npm ls nexum-ai --depth=0`，确认实际安装为唯一的 `1.4.0` 实例；如果显示旧版本或 empty，禁止直接运行 `bun run start`，先重新执行 `npm ci`。

## 校验

```bash
npm run typecheck
npm test
```

旧 SQLite 文件及其 `-wal`/`-shm` 文件不会被启动流程删除；切换到 PostgreSQL 后不会自动迁移旧 SQLite 会话，需要单独的数据迁移变更。
