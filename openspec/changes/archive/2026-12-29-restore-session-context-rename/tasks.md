# Tasks

## 1. 恢复工作区标签右键重命名链路

- [x] 1.1 直接由主 agent 执行本次单模块修复（无需派发子 agent，避免 `WorkspaceTabStrip` 与 `SessionWorkbenchPage` 的重叠写入）；先在 `WorkspaceTabStrip.spec.ts` 和 `SessionWorkbenchPage.spec.ts` 增加右键菜单、目标工作区、成功同步、失败保留输入与重试的失败测试，并运行聚焦 Vitest 确认测试因缺少右键接线而 RED。
- [x] 1.2 在 `WorkspaceTabStrip.vue` 恢复标签级 `contextmenu` 事件，以稳定工作区 ID和指针坐标向父页面发出事件并阻止该标签的默认菜单；在 `SessionWorkbenchPage.vue` 重新接入 `WorkspaceContextMenu`、`WorkspaceRenameDialog`、外部点击/Escape清理和 Store 重命名提交，保持提交中禁用、失败保留输入、成功后关闭并同步展示；运行聚焦 Vitest 确认 GREEN。
- [x] 1.3 补齐交互文档和回归验证，运行工作区/会话相关 Vitest、`npm run typecheck` 与前端构建检查，确认右击任意云端工作区标签可打开“重命名”并正确更新标签和当前会话标题。

## Workflow follow-up

- 通过 `openspec validate restore-session-context-rename --strict` 校验变更资产。
- 完成计划一致性审计、`code-review-spec` 和前端交互审计后，标记任务完成并提交。
- 任务集成后归档 OpenSpec change，并验证 `develop` 包含最终变更。
