# 云端会话标签右键重命名设计

## 目标

恢复云端会话页工作区标签的右键重命名能力。用户在任意同项目工作区标签上右击后，可以打开重命名菜单和弹窗；保存成功后，标签与当前会话标题同步更新，失败时保留输入并允许重试。

## 方案

- `WorkspaceTabStrip` 为标签恢复 `contextmenu` 事件，仅发出工作区 ID和鼠标坐标。
- `SessionWorkbenchPage` 负责菜单状态、目标工作区 ID、Escape/点击外部清理和重命名提交；菜单组件根据 ID 从 Store 读取当前名称。
- 复用现有 `WorkspaceContextMenu`、`WorkspaceRenameDialog` 和 `workspaceStore.renameWorkspace()`，不新增后端接口。
- 通过单元测试覆盖右键事件、菜单展示、成功同步、失败保留输入、重试和关闭行为。

## 范围边界

本次只恢复截图所示云端会话页的工作区标签重命名，不修改快速会话列表，也不恢复其他已移除的会话页功能。
