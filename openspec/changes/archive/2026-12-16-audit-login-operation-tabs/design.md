# Design

## Architecture

1. `AuditType` 统一区分 `LOGIN` 和 `OPERATION`。
2. `AuditEvent` 注解描述认证 Controller 的稳定动作编码、中文动作、对象类型和目标表达式；`AuditEventAspect` 在成功返回和异常路径分别写入成功/失败事件。
3. `AuditLogWriter` 负责平台范围、操作者、账号快照、请求 IP、User-Agent、traceId、限长和脱敏；现有业务审计服务通过它写入 `OPERATION`，避免重复实现。
4. `AuditLabelCatalog` 为历史编码提供后端中文回退标签；新事件直接保存稳定编码和展示标签，前端不维护业务翻译表。
5. 查询接口增加 `type=LOGIN|OPERATION` 筛选，响应增加 `auditType`、`actionLabel`、`targetTypeLabel`、`targetName`、`actorAccount`、`clientIp` 和 `userAgent`。

## Data flow

认证请求进入带注解的 Controller → AOP 读取请求和认证上下文 → 业务方法成功或抛出异常 → 独立事务写入登录审计；业务操作继续由现有领域服务触发统一写入器 → `/api/v1/audit/logs?type=...` 分页查询 → 前端按 Tab 映射筛选并展示。

## Consistency and security

- 审计写入使用独立事务，使失败登录和业务失败事件不因业务事务回滚而消失。
- 普通 GET 列表、审计查询、验证码接口不自动记录，避免噪声和递归。
- IP 取请求远端地址，必要时只接受受控代理头；User-Agent 限长保存。
- 详情只保存白名单摘要，统一替换 password、token、secret、apiKey；不得保存凭证原文。
- 历史记录的空新增字段通过类型/编码目录回退，不要求数据回填。

## Verification

- RED/GREEN：审计写入器、注解成功/失败、登录失败无会话仍落库、按类型查询、前端双 Tab 和 20 条分页。
- Broader：后端全量测试、前端 typecheck/unit、OpenSpec strict、API 文档覆盖和真实 PostgreSQL 页面验证。
