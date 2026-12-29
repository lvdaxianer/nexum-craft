# Proposal

## Why

项目云端会话页的工作区标签曾支持右击重命名，但在编辑器入口重构时右键菜单链路被移除，导致用户无法修改截图所示会话名称。现有工作区重命名 API、Store 和弹窗仍然存在，只需恢复会话页入口即可让已持久化的能力重新可达。

## What Changes

- 在云端会话页的工作区标签上恢复受限的右键菜单入口。
- 提供“重命名”操作，复用现有工作区重命名弹窗和 Store/API。
- 右击任意同项目工作区标签时按稳定工作区 ID打开重命名流程，并在成功后同步标签和当前会话标题。
- 定义菜单和重命名弹窗的 Escape、点击外部、路由切换、提交中、失败重试和成功关闭行为。
- 不改变快速会话列表的重命名入口，不新增后端 API。

## Capabilities

### New Capabilities

<!-- No new capability: this restores a requirement in the existing workspace resource capability. -->

### Modified Capabilities

- `workspace-resource-management`: 云端会话工作区标签重新提供重命名入口，并保持成功同步、失败保留输入和可重试的交互契约。

## Impact

- 前端：`WorkspaceTabStrip`、`SessionWorkbenchPage`、现有 `WorkspaceContextMenu`/`WorkspaceRenameDialog` 的会话页接线和测试。
- 数据/API：复用现有 `workspaceStore.renameWorkspace()` 与工作区名称更新 API，不修改服务端接口或数据库。
- 交互状态：恢复右键菜单定位、关闭清理、重命名提交状态和跨页面 Store 响应式更新。
