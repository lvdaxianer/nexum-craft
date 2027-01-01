# Spec Delta

## ADDED Requirements

### Requirement: Runtime bridge failures do not clear a valid platform session
前端 SHALL 只在平台认证边界确认用户会话失效时清理登录态；Runtime bridge 的下游鉴权、不可用或超时错误 SHALL 保留当前用户、当前路由和可恢复的会话上下文。

#### Scenario: Session page keeps login after Runtime authentication failure
- **WHEN** 已登录用户打开会话，Runtime bridge 返回下游服务鉴权错误
- **THEN** 前端保留平台登录态和会话路由，显示可理解的 Runtime 错误并允许重试，不跳转登录页

#### Scenario: Platform authentication failure still redirects
- **WHEN** 平台 API 确认用户 Access Token 失效且 Refresh Cookie 无法恢复
- **THEN** 前端清理本地登录态并跳转登录页，不进行无限重试

#### Scenario: Runtime recovery preserves the current session
- **WHEN** 用户在 Runtime 故障提示中重试且 bridge 恢复
- **THEN** 前端复用当前平台会话和原 Runtime Session，继续加载历史、状态和权限信息，不创建重复会话
