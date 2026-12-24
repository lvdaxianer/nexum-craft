# Nexum Craft Runtime

独立 Bun 服务承载 Nexum Runtime 和 Chat Protocol。PostgreSQL 保存 Nexum session、message、event、execution 和幂等记录；交付轮次、审核、执行证据仍由 Spring/PostgreSQL 的业务表保存。

## 启动

```bash
cd nexum-runtime
npm install

export NEXUM_MODEL_ID=poc-model
export NEXUM_MODEL_BASE_URL=https://api.example.com/v1
export NEXUM_MODEL_NAME=your-model
export NEXUM_MODEL_API_KEY=your-key
export NEXUM_AUTH_TOKEN=local-poc-token
export NEXUM_PORT=4317
export NEXUM_DATABASE_URL=postgresql://nexum_craft:CHANGE_ME@127.0.0.1:5432/nexum_craft
bun run start
```

Runtime 工厂会先用 `createOpenAICompatibleModelPort` 绑定引导模型，再调用 `createLocalRuntime({ model, persistence })`。也可以省略三个 `NEXUM_MODEL_*` 引导变量，让 Spring Boot 在创建项目会话前通过模型同步接口写入模型配置。服务监听 `NEXUM_HOST`（默认 `127.0.0.1`），`NEXUM_PORT` 和 `NEXUM_DATABASE_URL` 必填，协议默认前缀为 `/api/nexum`。数据库连接池和超时可通过 `NEXUM_DB_MAX_CONNECTIONS`、`NEXUM_DB_CONNECT_TIMEOUT_MS`、`NEXUM_DB_QUERY_TIMEOUT_MS`、`NEXUM_DB_TRANSACTION_TIMEOUT_MS`、`NEXUM_DB_CLOSE_TIMEOUT_MS` 调整。浏览器不应直接访问这个端口；由 Spring bridge 代为转发并注入 Runtime token。

Spring 与 Runtime 的交互协议见 [`docs/nexum-runtime-springboot-protocol.md`](../docs/nexum-runtime-springboot-protocol.md)。模型配置同步使用服务端专用的 `PUT /api/experimental/nexum/models` 和 `PUT /api/experimental/nexum/models/{id}/default`，不向浏览器暴露。

运行时要求 Bun `>=1.4.4`。启动会校验模型变量、Runtime token、端口范围、PostgreSQL 连接和 Nexum schema migration；数据库不可用或配置错误会在监听业务端口前快速失败。Runtime 只管理自己的 `nexum_*` 表，不写入 Spring Boot 业务表。

当前安装包为 `nexum-ai@1.1.2`，要求 Bun `>=1.4.4`。Runtime 同时注册本地 Token Usage Plugin 与内置 `requirement-orchestration` Plugin，并显式启用需求编排自动 Loop：复杂需求先分析，简单需求直接进入 Coding Loop。Token 用量 Plugin 通过 `run.usage` Hook 向 Spring 内部端点发送事件；启用统计时配置 `NEXUM_USAGE_SINK_URL`、`NEXUM_USAGE_SINK_TOKEN`，可选配置 `NEXUM_USAGE_SINK_TIMEOUT_MS`。

## 校验

```bash
npm run typecheck
npm test
```

旧 SQLite 文件及其 `-wal`/`-shm` 文件不会被启动流程删除；切换到 PostgreSQL 后不会自动迁移旧 SQLite 会话，需要单独的数据迁移变更。
