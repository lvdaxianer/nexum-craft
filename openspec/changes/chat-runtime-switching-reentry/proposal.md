# Proposal

## Why

当前共享聊天运行时虽然已经移到平台布局层，但路由切换时聊天槽位会短暂消失，页面组件卸载也会清空活动目标，导致前台 Chat Surface 进入空 session、SSE 被中止，返回后停在“正在加载聊天”或丢失正在追加的消息。用户需要在多个项目和会话之间切换时始终能看到已持久化消息，并能继续看到后台任务的回复。

## What Changes

- 保持布局层唯一 Chat Surface 和当前目标在路由过渡期间存活；聊天槽位暂时不存在时转移到隐藏保活槽位，而不是卸载或清空实例。
- 只有明确进入归档/无聊天页面时才停用前台目标；普通项目与会话页面卸载不再清空共享目标。
- 新目标完成解析和 adapter 准备后再激活，保留请求序列校验，避免旧页面异步结果覆盖新目标。
- 增加项目/会话切换、槽位消失、返回恢复和并发会话消息连续性的回归测试与浏览器验收。
- 不修改 Runtime 数据库、长事务、SSE 后端协议或现有 `nexum-ai` 依赖版本。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/session-runtime-switching`: 路由过渡和页面卸载不得中断当前聊天消息流；目标切换后必须继续显示历史和后续回复。

## Impact

- 前端：`PlatformLayout`、`SessionRuntimeHost`、快速会话聊天页、项目工作区会话页及相关单元/E2E 测试。
- Runtime/API：无接口和数据模型变化。
- 依赖：不修改任何依赖声明或 lockfile。
