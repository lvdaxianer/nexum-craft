# Proposal

## Why

点击“会话”时，Runtime bridge 返回的下游鉴权错误会被前端误判为平台登录失效，导致用户被清理登录态并跳转登录页。当前 MCP 全局同步接口也把 Runtime 服务令牌交给了只接受用户 Session 的认证链路，审核通过的 MCP 无法稳定同步到 Agent。

本次变更修正 Runtime 与平台之间的服务鉴权边界，并让下游 Runtime 故障以可恢复的错误呈现，不影响真实的平台登录态。

## What Changes

- 将 MCP active-config 调整为受保护的 Runtime 内部服务接口，校验服务令牌和平台 scope。
- 要求 Backend 配置 Runtime bridge token，缺失时启动失败而不是静默转发无凭证请求。
- 将 Runtime 下游 401/403 映射为稳定的 Runtime 上游错误，避免冒充平台用户认证失败。
- 前端仅在平台认证边界确认失效时清理登录态；Runtime bridge 故障保留当前登录态并提供可恢复错误。
- 补充服务鉴权、下游错误映射、MCP 同步和前端登录态保持的自动化测试及运行文档。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/mcp-global-runtime`: Runtime 使用服务身份读取平台级 MCP active-config。
- `platform/nexum-runtime-bridge`: bridge 区分平台认证失败与 Runtime 下游失败。
- `platform/frontend-auth-integration`: Runtime bridge 故障不得清理仍有效的平台登录态。

## Impact

- Backend Spring Security、MCP Runtime 配置接口、Nexum bridge 转发服务及错误码。
- `nexum-runtime` 的 active-config 请求路径和服务鉴权请求头。
- 前端 Nexum fetch 适配器及认证恢复测试。
- `.env.example`、本地启动脚本、`apis/mcp-management.md` 和 Runtime 运维文档。
