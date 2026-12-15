# Proposal

## Why

会话重命名时，列表组件和页面组件都会显示“会话名称已更新”，导致用户看到重复提示；列表组件还会在接口真正成功前显示成功，失败时会产生误导。现在需要让提示只反映已确认的持久化结果。

## What Changes

- 删除会话列表组件在发出重命名事件后的提前成功提示。
- 由页面层在重命名接口成功后显示唯一的成功提示，失败时只显示错误提示。
- 增加针对单次成功反馈和失败反馈的测试覆盖。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/quick-session-mode`: 明确会话重命名的成功反馈必须在持久化成功后只出现一次。

## Impact

影响 `SessionListPane`、`SessionModePage` 及其前端单元测试；不修改后端接口、数据模型或依赖。
