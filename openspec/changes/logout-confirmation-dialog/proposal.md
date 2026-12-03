# Proposal

## Why

当前退出按钮点击后会立即撤销会话并跳转登录页，误触会造成正在进行的工作被打断，也不符合平台管理类操作的预期交互。现在补充确认步骤，可以让用户明确表达退出意图，同时保留现有双 Token 撤销逻辑。

## What Changes

- 在工作台顶部“退出”按钮与实际退出接口之间增加确认弹框。
- 点击“取消”、关闭弹框或按 Escape 时保持当前会话，不调用退出接口。
- 点击“确认退出”后复用现有退出接口、loading 状态和登录页跳转行为。
- 增加组件测试和浏览器流程测试，覆盖取消、确认和重复点击场景。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/frontend-auth-integration`: 修改浏览器退出登录的交互契约，要求退出接口只能在用户确认后调用。

## Impact

- 修改 `frontend/src/components/navigation/AppHeader.vue` 的退出交互。
- 增加前端组件测试和 E2E 断言。
- 不修改后端接口、Token 生命周期或 API 契约。
