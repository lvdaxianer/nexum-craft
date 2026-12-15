# Tasks

## 1. 快速会话桥接修复

- [x] 1.1 为快速会话桥接增加平台 ID、Runtime ID、权限 query 转换与越权拒绝的 RED/GREEN 测试，并实现最小安全重写；验证 `ConversationSessionNexumBridgeServiceTest` 通过。
- [x] 1.2 完成实现审计与 broader verification；验证后端全量测试、前端全量单测、类型检查和 OpenSpec strict validate 通过。

## Workflow follow-up

- 通过代码审查、后端可靠性审查、前端交互影响审查和 per-task audit 后提交并合并到 `develop`。
- 归档 `session-id-forwarding` OpenSpec change，并验证归档后的规格与实现一致。
