# Design

## Context

当前 Runtime 使用 `nexum-ai@0.1.0-beta.4`，Spring Boot 已经掌握登录用户、平台、项目和工作区归属，并通过同源 Bridge 控制浏览器访问 Runtime。`0.2.0-beta.0` 提供 Session `extensionContext`、`run.usage` 事件和 `nexum.plugin-hook.v1`，可以把用量事实传给平台，但 Nexum 本身不负责业务聚合或计费。

本变更同时覆盖 Runtime、Spring Boot 和 Vue 页面。统计只针对当前用户，不实现多人排行、额度校验或模型调用阻断。

## Goals / Non-Goals

**Goals:**

- 为新建及恢复的 Session 注入可信的用户、平台、项目和工作区上下文。
- 通过 Hook 接收每次 Run 的 usage，并以幂等明细保存。
- 提供日、月、年及项目/用户筛选的统计 API。
- 在审计记录下提供可刷新、可筛选、可处理空/错状态的 Token 排行榜。
- 保持旧 Runtime API、现有会话流和交付工作流兼容。

**Non-Goals:**

- 不做 Token 配额、余额、限流或超额阻断。
- 不做多人用户之间的排行和共享 Session 的操作者拆分。
- 不把 Token 使用明细写入现有操作审计 `audit_logs`，两者分别表达业务用量和管理员操作。
- 不在本次实现供应商 Token 缺失时的精确补算或历史数据回填。

## Decisions

### 1. 使用 Runtime Plugin Hook 作为用量出口

在 `nexum-runtime/plugins/token-usage` 提供 `plugin.json` 和入口模块，声明 `run.usage` Hook。Runtime 创建/恢复 Session 后由 Spring Bridge 以受控方式激活该 Plugin；Hook 将带 `extensionContext` 的事件投递到 Spring 内部接收接口。选择 Hook 而不是让 Spring 解析 SSE，是因为 Hook 能在 Runtime 内部捕获完整 Run 结算事件，不依赖浏览器是否打开事件流。

### 2. 由 Spring 注入身份上下文

`HttpNexumSessionGateway` 和交付 Session 创建 Bridge 都从已认证的 `AuthenticatedUser`、项目和工作区解析上下文，覆盖客户端提交的同名字段后写入 Session `extensionContext`。上下文包含 `platformId`、`userId`、`projectId`、`workspaceId` 和 `scenario`。浏览器不被允许自行决定统计归属。

### 3. Spring 内部接收并幂等落库

Plugin 使用独立的 Runtime-to-Spring 共享密钥调用内部 usage ingest Controller。Controller 校验密钥、字段长度、非负数和业务 ID 格式后保存 `token_usage_events`。数据库对平台、事件 ID 和 Run ID 建立唯一约束；重复投递返回成功但不重复写入。统计查询基于该明细表使用原生聚合查询，避免把大量明细加载到 JVM。

### 4. 时间统一存储 UTC、边界按北京时间计算

事件时间存储为 `TIMESTAMPTZ`。查询参数使用明确的本地日期范围，服务端按 `Asia/Shanghai` 计算日/月/年 bucket 后转换为 UTC 条件。响应同时返回 bucket 标识和统计范围，前端不自行推断跨天边界。

### 5. 单一聚合 API 驱动排行榜页面

对外提供一个认证的 Token Usage 查询接口，返回当前用户汇总、项目排行和按时间 bucket 的序列；`granularity`、时间范围、项目/用户/工作区和分页均使用 query 参数。这样页面切换粒度时只替换查询状态，不复制多套接口。

### 6. Hook 失败与统计失败不阻断 Agent

Hook 使用有限超时并记录脱敏的失败诊断；Nexum 的 Hook 隔离保证接收端不可用时 Agent 仍可完成。统计属于审计/分析数据，允许短暂缺失，但明细接口保持幂等，后续可通过 Runtime 事件日志补偿。本次不实现补偿任务，风险在运行文档中明确。

### 7. 前端复用 Element Plus 和现有审计页面模式

排行榜页面复用现有 Element Plus Select、DatePicker、Table、Pagination 和状态组件能力，并沿用 `AuditLogPage` 的页面标题、筛选同步 URL、loading/error/empty 模式。项目排行使用稳定项目 ID 作为行 key，刷新期间保留旧结果，防止列表闪烁；筛选请求使用序列号忽略过期响应。

## Risks / Trade-offs

- [Hook 投递失败导致统计缺口] → 使用短超时、受控重试和失败诊断；明细以事件 ID 幂等，为后续补偿保留入口。
- [供应商不返回 prompt/completion Token] → 保存缺失状态，不伪造精确总量；页面展示“不可精确统计”标识。
- [Runtime 与 Spring 共享密钥配置错误] → Runtime 启动时校验统计出口配置格式；接收接口拒绝缺少或不匹配的密钥。
- [大范围报表查询变慢] → 聚合查询使用时间、平台、项目和用户索引；项目排行分页并限制单页大小。
- [升级期间旧 Session 没有 extensionContext] → 每次后端获取/恢复绑定时刷新可信上下文并确保 Token Plugin 激活；旧事件不做回填。
- [本机 Bun 版本低于依赖要求] → 升级前置检查要求 Bun `>=1.4.4`，在 Runtime 类型检查和测试前显式验证。

## Migration Plan

1. 先升级 `nexum-ai` 依赖和锁文件，再部署后端迁移创建用量明细表。
2. 配置 Runtime Plugin 根目录、Spring usage ingest 地址和共享密钥；未配置时统计能力降级为不可用，不影响主服务启动之外的既有功能。
3. 发布后端接收/查询 API 与前端页面，使用新建 Session 产生首批数据并核对项目、用户、时间 bucket。
4. 回滚时停用前端入口和 Plugin 配置即可；已写入的 `token_usage_events` 保留，不影响现有 Session、项目或审计日志。

## Open Questions

无。当前单用户范围、时间口径、Hook 入口、API 形态和页面职责已由需求确认。
