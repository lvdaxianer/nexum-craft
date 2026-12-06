# Proposal

## Why

Nexum 已经能够在一次 Agent Run 结束时报告模型用量，但平台目前没有把这类用量绑定到项目和当前用户，也没有审计页面帮助管理员按时间查看消耗。现在引入 `nexum-ai@0.2.0-beta.0` 的 Hook 能力，把每次运行的 Token 用量沉淀为可幂等查询的审计数据，并在审计记录下提供 Token 排行榜。

## What Changes

- 升级前端与独立 Runtime 使用的 `nexum-ai` 到 `0.2.0-beta.0`，同步锁文件和 Runtime 说明。
- 在创建 Nexum Session 时由服务端绑定平台、项目、工作区和当前用户上下文。
- 通过 `run.usage` Hook 接收 prompt、completion、context Token 和模型调用次数，保存不可重复消费的用量明细。
- 提供按天、月、年，以及项目和当前用户维度查询 Token 总量与明细的认证 API。
- 在「审计记录」下新增「Token 排行榜」子页面，展示项目排行、当前用户总消耗和时间粒度筛选。
- 本次不实现额度、限流或阻断模型调用；Token 统计失败不影响 Agent 主流程。

## Capabilities

### New Capabilities

- `platform/token-usage-audit`: 记录并查询按项目、当前用户和时间粒度聚合的 Nexum Token 使用量，并提供审计排行榜页面。

### Modified Capabilities

- 无。

## Impact

- Backend：新增 Token 用量明细/聚合模型、数据库迁移、认证查询 Controller、内部 Hook 接收边界和 API 文档。
- Runtime：升级 `nexum-ai`，启用 Plugin Hook，向平台内部用量接收边界发送 `run.usage` 事件。
- Frontend：新增审计子路由、Token 排行榜页面、查询 API、加载/空数据/错误状态和测试。
- Data：用量事件以 UTC 持久化，按 Asia/Shanghai 计算日/月/年边界；使用事件 ID 和 Run ID 防止重复统计。
- Operational：本地 Runtime 需要 Bun `>=1.4.4`；供应商未返回真实 Token 时保留缺失字段并在统计结果中标记为不可精确计量。
