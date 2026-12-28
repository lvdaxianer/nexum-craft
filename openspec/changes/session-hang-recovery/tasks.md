# Tasks

## 1. 全局 Loading 的有界恢复

- [x] 1.1 在 `global-loading.spec.ts` 或现有反馈测试中增加超时释放、来源快照和重复 stop 的失败测试；运行 focused Vitest，确认测试因缺少有界任务行为而失败。
- [x] 1.2 在 `global-loading.ts` 和 `GlobalLoadingIndicator.spec.ts` 实现安全来源、活动任务快照与统一超时兜底；运行反馈 focused tests，确认全局遮罩在任务终态和超时后都关闭。
- [x] 1.3 在 `client.ts` 增加 API 请求来源传递，并验证 401 刷新/重试完成或失败后 Loading stop 只执行一次；运行 `client.spec.ts` 和相关 API 测试。

## 2. 会话页面局部恢复与运行时切换

- [x] 2.1 为快速会话列表、标签和详情请求增加静默 Loading 选项，并先写请求参数和页面行为的失败测试；运行对应 Vitest，确认测试先失败。
- [x] 2.2 修改 `SessionModePage.vue`、`quick-session-api.ts` 和 `SessionChatPane.vue`，让会话恢复使用局部状态、保留旧运行时直到新目标成功激活，并保证失败可重试；运行 SessionModePage、SessionChatPane 和 API focused tests。
- [x] 2.3 增加运行时 Host/SessionChatPane 的单实例与旧结果隔离回归测试；运行相关测试，确认 DOM 只保留一个前台聊天实例且旧目标结果不会覆盖新目标。

## 3. 集成验证与交付审计

- [x] 3.1 运行 OpenSpec 严格校验、前端全量单元测试、类型检查和生产构建，确认本 change 的行为契约与实现一致。
- [x] 3.2 完成代码审查和交互审查，重点验证加载、失败、认证失效、重复选择、慢网络、键盘可操作性和现有用户 CSS 改动保留；修复审查发现并重新运行验证。

## Workflow follow-up

- OpenSpec change 完成后执行 `openspec verify`，通过所有工作流审计后归档 change。
- 将任务分支提交并合并回 `develop`，合并时保留集成工作树现有的用户 CSS 修改。
