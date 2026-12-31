# Spec Delta

## ADDED Requirements

### Requirement: Runtime downstream authentication failures use a separate error boundary
平台 SHALL 将 Runtime 下游的鉴权失败与平台用户会话鉴权失败区分返回；下游失败不得伪装成浏览器平台 Access Token 失效。

#### Scenario: Runtime rejects the bridge service token
- **WHEN** 已认证用户访问合法的会话 bridge，且 Runtime 因服务令牌缺失、错误或失效返回 401 或 403
- **THEN** 平台返回稳定的 Runtime 上游错误及 traceId，不触发浏览器的全局登录态清理

#### Scenario: Platform user token is invalid
- **WHEN** 浏览器访问受保护 bridge 时平台用户 Access Token 无效，且请求尚未进入 Runtime 转发
- **THEN** 平台返回平台认证错误，客户端可按现有刷新失败流程清理登录态并回到登录页

#### Scenario: Runtime is unavailable
- **WHEN** Runtime bridge 连接失败、超时或返回未预期的上游错误
- **THEN** 平台返回稳定、可重试的 Runtime 错误，不返回原始上游响应、令牌或内部异常详情
