# Tasks

## 1. Runtime MCP 内部鉴权

- [x] 1.1 将 active-config 改为内部 Runtime 路由并实现服务令牌、平台 scope 和安全错误校验；通过 Backend Controller/Service 测试验证有效令牌成功、缺失/错误令牌拒绝、跨平台 scope 拒绝
- [x] 1.2 更新 MCP 管理 API 文档，说明内部调用方、Authorization 与平台 scope 请求头、成功/失败响应和禁止浏览器调用；通过文档自检与 `openspec validate --strict` 验证

## 2. Runtime bridge 错误边界

- [x] 2.1 让 Backend 缺失 Runtime bridge token 时 fail-fast，并同步 `.env.example`、本地启动说明和部署文档；通过配置测试和启动配置检查验证
- [x] 2.2 将 Runtime 下游 401/403、连接失败和超时映射为稳定的 `DELIVERY_NEXUM_UNAVAILABLE` 响应，保留平台用户认证失败路径；通过 bridge 服务测试验证状态码、错误码、响应脱敏和 traceId

## 3. Runtime MCP 客户端同步

- [x] 3.1 让 Runtime 使用内部 active-config 路径与服务令牌同步平台 MCP；通过 Runtime 单元测试验证请求路径、请求头、平台 scope、响应校验和失败保留 last-known-good 集合

## 4. 前端登录态保护

- [x] 4.1 调整 Nexum bridge fetch 的错误分类，使 Runtime 503/下游错误不触发全局登录态清理，平台认证 401 仍只刷新并最多重试一次；通过前端 API 测试验证登录态保持、刷新失败跳转和并发刷新单飞

## 5. 集成验证

- [ ] 5.1 在本地同时启动 Backend 与 Runtime，验证进入“会话”不退出登录、Runtime 配置缺失时显示可恢复错误、配置恢复后原会话可继续；运行后端测试、前端测试、Runtime 测试、生产构建和浏览器 smoke

## Workflow follow-up

- 通过 code review、日志边界、后端可靠性、前端交互和项目卫生审计后，逐任务提交并合并到 `develop`。
- 所有任务完成后执行 OpenSpec verify，归档变更并验证 `develop` 包含最终合并结果。
