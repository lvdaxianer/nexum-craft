# Proposal

## Why

会话切换期间前台聊天组件会被销毁并重新创建，叠加认证刷新和全局 Loading 计数后，页面偶发停留在可锁定点击的“正在加载”遮罩中。用户无法展开会话，也无法从失败状态恢复；需要让前台聊天生命周期稳定，并让阻塞性加载具备可诊断、可恢复的边界。

## What Changes

- 会话切换时保留唯一的前台 Chat Surface，只有新目标元数据确认成功后才切换目标；旧目标只释放浏览器事件流，不取消 Runtime 任务。
- 为快速会话恢复增加可取消/可超时的生命周期边界，避免旧请求或旧目标结果覆盖当前目标。
- 将会话元数据和后台轮询与全屏 Loading 解耦；全屏遮罩只用于明确的阻塞操作，并在异常、超时和认证恢复失败时可靠释放。
- 为全局 Loading 增加请求来源诊断信息和超时兜底，避免单个异常请求永久锁定页面，并保留可操作的会话重试状态。
- 补充会话切换、重复选择、认证刷新失败和 Loading 释放的回归测试。

## Capabilities

### New Capabilities

- `platform/session-loading-recovery`: 全局加载状态的可恢复边界、请求来源诊断和会话页面的非永久阻塞行为。

### Modified Capabilities

- `platform/session-runtime-switching`: 会话切换和恢复必须保持单一前台聊天实例，并在加载失败时保留可操作上下文。

## Impact

- 前端：`SessionChatPane.vue`、`SessionRuntimeHost.vue`、全局 Loading 状态与 HTTP Client、相关单元测试。
- 不新增后端 API 或依赖；现有认证刷新和 Nexum SSE 契约保持兼容。
- 现有用户未提交的布局 CSS 不属于本 change 的修改范围。
