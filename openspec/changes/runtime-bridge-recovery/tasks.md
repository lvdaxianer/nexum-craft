# Tasks

## 1. Runtime 持久化边界自检

- [x] 1.1 为 PostgreSQL URL 的无凭据连接身份解析与一致性比较编写 Bun 单元测试，先证明错配会失败。
- [x] 1.2 在 Runtime 启动链路接入 `NEXUM_PLATFORM_DATABASE_URL` 自检，确保错误发生在监听端口前且不泄露凭据。
- [x] 1.3 增加 `scripts/start-local-runtime.sh`，要求两个数据库配置显式存在并转发平台边界。
- [x] 1.4 更新 `.env.example`、`backend/README.md`、`nexum-runtime/README.md` 和根 README 的本地启动契约。

## 2. Spring 桥接恢复诊断

- [x] 2.1 先在 `HttpNexumSessionGatewayTest` 增加 Runtime `NEXUM_SESSION_NOT_FOUND` 响应的失败测试。
- [x] 2.2 将该响应映射为包含数据库对齐/重启提示的 `DELIVERY_NEXUM_UNAVAILABLE` details.reason。
- [x] 2.3 验证普通 404、超时和不可达仍保持原有稳定错误语义，且不自动创建或删除 Session。

## 3. 验证与收口

- [x] 3.1 运行 Runtime Bun 测试和类型检查。
- [x] 3.2 运行后端桥接与会话恢复相关目标测试。
- [x] 3.3 运行 OpenSpec 严格校验、代码审查和任务关闭审计。
