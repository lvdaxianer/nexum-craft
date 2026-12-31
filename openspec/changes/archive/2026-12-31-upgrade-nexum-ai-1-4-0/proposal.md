# Proposal

## Why

上游 `nexum-ai` 已发布 `1.4.0`（上游标签 `v1.4.0`，提交 `f243bb972fb0`），带来持久化 GoalRun 与确定性 Goal 监督器、Goal 完成边界与自动续跑、跨模块结构化错误契约、ChatSurface 任务进度看板与滚动/状态修复，以及 opt-in 的 Browser Runtime 双模式。当前前端和独立 Runtime 仍锁定 `1.3.5`，无法接收这些修复与能力；同时 1.4.0 新增的恢复事件序列会让现有前端把非最终恢复误判为完成或失败。

## What Changes

- 将 `frontend` 与 `nexum-runtime` 的 `nexum-ai` 精确依赖统一升级到 `1.4.0` 并更新两个 `package-lock.json`。
- 前端新增恢复事件分类与按 `runID` 关联的跟踪器，区分 `session.recovery.pending`、`run.settled(result="recovery_waiting")`、`goal_mode` 瞬态失败与不可恢复的 `goal_supervisor` 失败。
- 监控 Hub 在非最终恢复期间保持 `RUNNING` 状态并继续订阅后台 SSE；完成通知与交付物生成不再因瞬态恢复失败提前发送失败通知或中断消费。
- 保留现有 Spring 会话桥接路径白名单和 Runtime 工厂配置；Browser Runtime 保持未配置（opt-in 关闭），需求编排自动插件继续显式启用。
- 同步版本契约测试、Runtime README、部署文档与主规格中的版本锁定要求。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 版本锁定从 `1.3.5` 更新为 `1.4.0`；保留目标模式显式 `deny` 优先与幂等结算约束，并补充前端对 1.4.0 Goal 恢复事件序列的非终态投影要求。

## Impact

- 依赖：`frontend/package.json`、`frontend/package-lock.json`、`nexum-runtime/package.json`、`nexum-runtime/package-lock.json`。
- 前端适配：`frontend/src/utils/nexum-recovery-events.ts`（及测试）、`progress-hub.ts`、`chat-completion-notify.ts`、`DeliveryWorkbenchPage.vue`、中英文 i18n 文案、版本契约测试。
- 文档与规格：`nexum-runtime/README.md`、`docs/operations/physical-machine-deployment.md`、本 change 与 `platform/nexum-runtime-bridge` 主规格。
- 不改动数据库结构、Spring Boot API 契约、Browser 外部依赖或运行时环境变量；上游仍保留 `failureCode`/`errorCode` 兼容字段。
