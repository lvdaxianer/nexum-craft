# Proposal

## Why

会话聊天消息区在上滑查看历史时偶发无法继续滚动，并出现上下跳动。聊天 Surface 的自动跟随底部、消息高度懒加载和嵌套滚动链路同时生效，导致用户手势与程序滚动互相争抢，需要修复核心聊天阅读路径。

## What Changes

- 为主会话页和会话聚焦抽屉的原生 Chat Surface 建立稳定的垂直滚动边界。
- 在用户上滑后保持阅读位置，禁止自动跟随底部逻辑把用户拉回去。
- 避免消息项高度懒加载或重排导致滚动位置上下跳动。
- 增加聊天滚动回归测试，覆盖空闲会话、流式输出和历史消息加载场景。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/nexum-runtime-bridge`: Chat Surface 的消息阅读交互必须允许用户稳定上滑查看历史，不得被自动跟随底部或布局重排打断。

## Impact

前端 `AgentChatSurface` 及其单元测试，可能涉及会话工作台的聊天容器样式；不修改后端 API、Runtime 协议或第三方依赖版本。
