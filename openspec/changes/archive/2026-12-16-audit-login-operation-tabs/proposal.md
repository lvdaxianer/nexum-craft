# Proposal

## Why

审计页面当前把后端动作编码和对象类型直接展示给用户，例如 `WORKSPACE_RENAMED` 和 `WORKSPACE`，无法快速理解；同时登录行为没有进入审计表，登录日志与业务操作日志也没有分层。真实接口已有 83 条操作记录，但页面按 5 条分页且缺少日志分类，审计使用效率很低。

## What Changes

- 建立 `LOGIN` / `OPERATION` 两类审计事件，保留一张审计表和统一查询边界。
- 增加后端统一审计写入器、动作/对象中文标签目录，以及认证 Controller 的 `@AuditEvent` 注解切面。
- 记录登录成功、失败、退出、刷新、会话失效和限流等认证事件；现有业务操作审计统一写入操作类型。
- 审计响应返回日志类型、中文动作、中文对象、对象标识、真实客户端 IP、操作者账号和安全详情。
- 前端将审计页面拆为「登录日志」和「操作日志」两个 Tab，默认每页 20 条，详情展示 traceId。
- 同步审计与认证 REST 文档、OpenSpec 主规格和迁移/测试。

## Capabilities

### New Capabilities

- `platform/audit-log-taxonomy`: 统一登录与操作审计分类、事件元数据和中文展示语义。

### Modified Capabilities

- `platform/audit-log-query`: 支持按日志类型分页查询，并返回可读审计字段。
- `identity/auth-session`: 认证会话事件进入登录审计日志。
- `platform-api-contract`: 审计查询响应继续使用统一成功包装，并明确新增字段。

## Impact

- 后端审计实体、迁移、写入服务、认证 Controller/AOP、审计查询 DTO/Repository/Controller。
- 前端审计 API、Pinia store、审计页面和单元测试。
- `apis/audit.md`、`apis/auth.md` 及平台 OpenSpec 规格。
- 不新增外部依赖；不记录密码、Token、Cookie 或原始请求体。
