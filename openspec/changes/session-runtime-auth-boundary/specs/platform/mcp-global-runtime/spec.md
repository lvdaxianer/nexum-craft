# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime reads only the platform active MCP set
Runtime SHALL 通过受保护的内部接口读取指定平台当前 `APPROVED` 且启用的 MCP 配置，并校验 Runtime 服务令牌、平台 scope、配置版本和响应 schema；浏览器不得直接调用该接口。

#### Scenario: Active configuration excludes pending resources
- **WHEN** Runtime 使用有效服务令牌请求平台有效 MCP 配置
- **THEN** 响应只包含当前平台中已审核、已启用且为当前版本的 MCP，不包含待审核、驳回、停用或其他平台资源

#### Scenario: Invalid internal request fails closed
- **WHEN** Runtime Token 缺失或无效、平台 scope 不匹配或响应 schema 无法校验
- **THEN** 平台拒绝本次同步，不把未验证配置注册到 Agent 工具目录，并返回稳定的服务鉴权或配置错误

#### Scenario: User session credentials are not required
- **WHEN** Runtime 使用配置的内部服务令牌请求 active-config
- **THEN** 请求不依赖浏览器用户 Session，不会因为没有用户 Access Token 而被拒绝，也不会创建或修改用户登录会话
