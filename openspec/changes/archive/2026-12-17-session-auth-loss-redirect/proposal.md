# Proposal

## Why

当前浏览器在 Access Token 失效且 Refresh Cookie 无法恢复时，只把后端的“未认证”展示在业务页面上，页面仍保留旧的管理员界面状态。用户无法明确知道需要重新登录，后续操作也会持续失败。

## What Changes

- 为受保护 API 增加统一的认证失效通知机制。
- 当刷新失败、没有可用刷新处理器，或重试请求仍返回 401 时，清理前端内存会话并进入登录恢复路径。
- 登录、刷新等显式跳过认证的请求不触发认证失效跳转。
- 增加回归测试，覆盖刷新失败、重试后 401 和认证请求豁免场景。

## Capabilities

### New Capabilities

### Modified Capabilities

- `platform/frontend-auth-integration`: Refresh Cookie 失效时，浏览器不仅清理会话，还必须提供可执行的重新登录路径。

## Impact

- 影响 `frontend/src/api/client.ts` 的 401 处理和 `frontend/src/modules/auth/stores/auth.store.ts` 的会话清理流程。
- 影响前端错误状态的跨页面一致性；不新增后端接口，不改变认证凭证格式或密码传输方式。
