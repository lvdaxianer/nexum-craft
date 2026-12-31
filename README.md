# Nexum Craft

Nexum Craft 是基于 Vue、Spring Boot 和 nexum-ai 的私有化 AI Coding 平台。

## 当前阶段

第一阶段先完成前端原型，页面通过 Mock API 跑通；当前模型、项目、工作区、工作台和 Coding 文件接口已接入 Spring Boot 真实 API。

## 技术方向

- 前端：Vue 3、TypeScript、Vite、Pinia、SCSS
- 业务后端：Spring Boot
- Agent Runtime：Bun + nexum-ai
- 存储：Spring/PostgreSQL 保存业务事实，Nexum/Bun 使用 PostgreSQL 保存可恢复会话，部署 POC 产物写入 `.delivery-runs/{roundId}`

## 交付 POC

最小闭环已经按“需求材料 → PRD → OpenSpec → 开发 → 测试 → 部署/验收”建模。Spring Boot 提供交付 REST API 和 round-scoped Nexum bridge；独立 `nexum-runtime` 提供 Nexum Chat Protocol。启动顺序、模型注入、SQLite 路径和 API 字段见 [apis/delivery.md](apis/delivery.md) 与 [nexum-runtime/README.md](nexum-runtime/README.md)。浏览器不直接持有 Nexum Runtime token。

前端本机默认使用 HTTP API 模式；如只做页面开发，可设置 `VITE_DELIVERY_MODE=mock` 回退到现有演示适配器。

本机验收可直接运行 `./scripts/delivery-poc-smoke.sh`。脚本会启动带模型配置的 Nexum Runtime，验证认证、Capabilities、Session 与 PostgreSQL 恢复，再执行 Spring/H2 交付闭环和前端生产构建。

本地 Spring 与 Runtime 必须使用同一套 PostgreSQL 数据库，以便 Runtime 读取平台保存的 Session 绑定。设置
`SPRING_DATASOURCE_URL`、`NEXUM_DATABASE_URL`、`NEXUM_AUTH_TOKEN`、`NEXUM_BRIDGE_TOKEN` 和
`NEXUM_PORT` 后，执行 `./scripts/start-local-runtime.sh`；`NEXUM_BRIDGE_TOKEN` 必须与
`NEXUM_AUTH_TOKEN` 完全一致，Backend 缺失或仅包含空白的桥接令牌会在启动阶段拒绝加载配置。
启动前会校验数据库主机、端口和名称，错配时不会监听 Runtime 端口。不要把真实令牌写入仓库、日志或浏览器配置。

## Spring Boot SQLite POC

不依赖 PostgreSQL 时，可以用 SQLite 跑通模型 → 项目 → 工作区 → 工作台 → Coding 的最小闭环：

```bash
SPRING_PROFILES_ACTIVE=poc \
mvn -f backend/pom.xml spring-boot:run
```

POC 默认把业务数据库写入仓库根目录 `runtime/nexum-craft.sqlite`，工作区文件和中间产物写入 `runtime/workspaces`，Skill 文件写入 `runtime/skill-files`。Maven 启动时以 `backend/` 为项目基准目录，默认通过 `${user.dir}/../runtime` 解析到仓库根；这些目录不进入 Git，删除 `runtime/` 会清理本地 POC 数据。从 Git worktree 启动时，应将 `NEXUM_RUNTIME_ROOT` 显式设置为主项目的绝对 `runtime/` 路径。SQLite profile 使用小连接池，审计写入与业务事务保持一致，适合本地闭环验证，不作为生产并发数据库配置。

已有旧版本数据时，先将 `backend/runtime/` 的内容复制到仓库根目录 `runtime/`，再启动新配置；`backend/runtime/` 仅作为迁移前的遗留目录，不再作为运行时默认位置。
