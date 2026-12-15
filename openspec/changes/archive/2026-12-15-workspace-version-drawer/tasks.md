# Tasks

## 1. 交互契约与测试

- [x] 1.1 为 `WorkspaceSyncStatusPanel` 增加版本入口打开事件测试，验证点击不再产生版本路由链接并发出打开请求；通过 `WorkspaceSyncStatusPanel.spec.ts` 验证
- [x] 1.2 为版本抽屉组合和时间线嵌入模式增加测试，验证工作区 ID 加载、右侧抽屉语义、关闭事件和独立页面导航兼容；通过新增组件测试与 `WorkspaceVersionTimeline.spec.ts` 验证
- [x] 1.3 为会话资源抽屉和工作区详情抽屉增加集成测试，验证版本抽屉打开时父层保持挂载、关闭后父层恢复；通过 `SessionWorkbenchPage.spec.ts` 与 `WorkspaceDrawer.spec.ts` 验证

## 2. 右侧版本抽屉实现

- [x] 2.1 新增 `WorkspaceVersionDrawer`，复用 `AppDrawer` 和 `WorkspaceVersionTimeline`，按稳定工作区 ID 加载版本内容并支持嵌套 z-index；通过组件测试验证打开、关闭和加载状态
- [x] 2.2 为 `WorkspaceVersionTimeline` 增加嵌入模式，抽屉中隐藏页面返回导航，独立 `/workspaces/:id/versions` 页面保持现状；通过页面测试和类型检查验证
- [x] 2.3 将 `WorkspaceSyncStatusPanel` 的版本入口改为事件按钮，并在会话资源抽屉与工作区详情抽屉接入版本抽屉；通过相关集成测试验证两个入口行为一致

## 3. 验证与交付

- [x] 3.1 运行工作区与会话相关 Vitest、前端类型检查和生产构建，确认无回归
- [x] 3.2 运行 `openspec validate workspace-version-drawer --strict`，并核对实现与 proposal/spec/design/tasks 一致

## Workflow follow-up

- 完成代码审查、前端交互规范审计和每任务验证后提交任务分支。
- 将任务分支合并回 `develop`，验证祖先关系后清理任务工作树。
- 归档 OpenSpec change 并验证归档后的主规范状态。
