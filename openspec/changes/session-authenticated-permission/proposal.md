# Proposal

## Why

云端会话的权限设置请求由 Nexum Chat adapter 内部直接调用全局 `fetch`，没有复用平台登录后的 Access Token，因此 Spring bridge 返回 `401 未认证`，权限面板错误地显示“未认证”。同时，聊天组件在业务 adapter 准备前就绪时会短暂连接默认的 `127.0.0.1:4097`，造成额外的连接失败噪声。

## What Changes

- 新增统一的带平台认证头的 Nexum adapter 封装，覆盖权限策略读取和修改请求。
- 工作区会话与交付会话统一使用该封装，保持现有消息发送和 SSE 事件认证行为。
- 只有在真实会话 adapter 准备完成后才挂载云端聊天组件，避免误连默认 Runtime 地址。
- 增加回归测试，验证权限策略请求携带当前 Access Token，且 adapter 尚未就绪时不会挂载聊天组件。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: Nexum bridge 的权限交互必须继承浏览器当前平台会话认证，并避免未配置 adapter 时的默认 Runtime 请求。

## Impact

- 影响 `frontend/src/api`、聊天组件、工作区 Session adapter、Delivery adapter 和相关前端测试。
- 不修改后端公开 API、数据库结构或 Runtime 配置；继续通过现有同源 Spring bridge 访问 Nexum Runtime。
- 不升级 `nexum-ai` 依赖，应用层补齐其权限策略请求的认证传递。
