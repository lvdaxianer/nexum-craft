# Proposal

## Why

工作区会话的 SSE 事件流在自动重连或多个事件流请求更新同一 `SessionBinding` 时发生 JPA 乐观锁冲突，导致已经提交的 `text/event-stream` 响应被异常处理器错误地当作 JSON 响应处理，最终在前端显示“Nexum 事件流连接失败”。现在需要修复该并发与错误边界，保证 Agent 运行期间事件可持续观察和恢复。

## What Changes

- 将会话事件序号 checkpoint 更新改为按平台和工作区隔离的原子单调更新，重复或乱序事件不回退序号，也不因并发重连抛出实体乐观锁异常。
- 将 checkpoint 持久化失败从 SSE 主链路中隔离；事件流已经提交后不再尝试写普通 JSON 错误响应。
- 保持现有 Chat Protocol、同源 bridge、认证、工作区授权和 `afterSequence` 重连语义不变。
- 增加并发序号更新、SSE checkpoint 失败恢复和已提交响应错误边界的自动化测试。
- 不升级或修改 `nexum-ai` 依赖。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 有序事件订阅在并发重连、重复 checkpoint 和 checkpoint 持久化异常时仍须保持可恢复且不因平台侧序号写入冲突断流。

## Impact

- 后端 `platform.session` 的 `SessionBindingRepository`、`SessionBindingService` 和 `SessionNexumBridgeService`。
- 后端 Session bridge 测试及持久化测试。
- `openspec/specs/platform/nexum-runtime-bridge` 的事件恢复行为增量规范。
- 不新增外部 API 路由，不修改数据库结构或前端依赖；现有 `version` 字段继续用于实体状态变更。
