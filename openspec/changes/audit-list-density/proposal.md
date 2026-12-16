# Proposal

## Why

当前审计列表只展示时间/操作者、动作、对象和结果，详情弹窗却包含账号、日志类型、客户端 IP、User-Agent、TraceId 等关键上下文。管理员必须频繁打开详情才能完成基本定位，列表与详情的信息层级不一致。

本次按已确认的 B 方案，将详情中的核心定位字段前置为两行摘要，保留详情作为完整上下文查看入口。

## What Changes

- 将登录日志和操作日志的列表行统一为两行摘要布局。
- 首行展示日志类型、中文动作、结果和详情入口。
- 次行展示操作者/账号、对象/作用域、时间和客户端 IP。
- 以辅助元数据显示 TraceId；完整 User-Agent 和详情正文继续放在详情弹窗。
- 在中等和窄屏宽度下保持核心字段可读，不再直接隐藏动作或对象信息。
- 增加列表字段展示、长文本截断和键盘/辅助技术语义的前端测试。

## Capabilities

### New Capabilities

- `platform/audit-list-presentation`: 规定登录和操作审计列表如何呈现可定位的核心字段，并与详情视图分层。

### Modified Capabilities

- 无。审计查询 API、响应字段和真实数据来源不变。

## Impact

- 影响 `frontend/src/modules/audit/pages/AuditLogPage.vue` 及对应单元测试。
- 不新增依赖，不修改后端接口、数据库结构或生产数据。
- 继续使用现有 `AuditRecord` 字段和列表分页、筛选、详情请求流程。
