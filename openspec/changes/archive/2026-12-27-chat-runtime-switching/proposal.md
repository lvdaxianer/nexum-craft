# Proposal

## Why

项目工作区和快速会话目前分别在路由页面中创建聊天组件，切换路由会销毁旧组件、重新创建 adapter，并把历史加载、SSE 建连和个人 Skill 同步串在同一次进入流程里。结果是旧 SSE 生命周期不稳定，页面可能卡在“正在加载聊天/正在同步个人 Skill”，返回会话时还可能出现消息短暂消失；这不能达到 Nexum Test 中单一 ChatSurface 通过 session ID 平滑切换的体验。

现在需要把浏览器聊天连接与页面路由解耦：后台任务继续由 Runtime 执行，前端离开目标时只释放旧 SSE，回来再以持久化 session 状态和历史恢复视图；个人 Skill 的版本/指纹同步继续保持可重试，但不得阻塞历史和任务状态展示。

## What Changes

- 在平台布局层引入一个跨项目/会话路由常驻的聊天运行时，只保留一个活动 Chat Surface。
- 通过稳定的 adapter proxy 和 session 生命周期切换项目工作区会话与快速会话，切换时取消旧 SSE、忽略旧异步结果并恢复新目标的状态、历史和事件流。
- 让项目页和会话页注册当前聊天目标，而不再各自销毁并重建聊天元素。
- 修复自定义聊天元素注册与 adapter 转发时序，避免元素未升级或 adapter 丢失导致的永久加载状态。
- 将个人 Skill 指纹/版本同步从聊天历史加载中解耦；同版本跳过同步，版本变化后台执行，失败时保留聊天可读性并提供可重试状态。
- 保持 Runtime 任务在路由切换期间继续执行；本变更不把 SSE 放入长事务，也不引入数据库写锁。

## Capabilities

### New Capabilities

- `platform/session-runtime-switching`: 提供跨路由的单一聊天运行时、可取消的 SSE 生命周期、session 状态/历史恢复和项目/快速会话目标切换语义。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 修改 Chat Surface 的切换、断线恢复和个人 Skill 同步不阻塞要求。
- `platform/quick-session-mode`: 修改快速会话重新进入和跨路由切换时的聊天恢复行为。
- `platform/parallel-session-focus`: 明确从监控卡片进入完整会话页后复用同一聊天运行时，不产生第二个聊天实例。

## Impact

- 前端：`PlatformLayout`、项目工作区会话页、快速会话页、`AgentChatSurface`、session adapter 工厂和相关 Pinia/store。
- 前端测试：聊天生命周期、目标注册、Skill 同步解耦、路由切换和 SSE 取消/恢复测试；必要时增加 Playwright 网络层验证。
- 后端 API：不新增公共路由；复用现有 session state/history/events 和 Skill fingerprint/version 接口。
- Runtime：继续使用已有持久化消息、执行状态和有序事件，不改变任务执行边界。
