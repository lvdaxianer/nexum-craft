# Design

## Decisions

1. **元素引用驱动 Teleport 目标**
   `teleportTarget` 保存解析后的 `HTMLElement`（优先当前路由挂载槽，其次持久 stash），`slotTargetChanged` 直接比较 DOM 节点引用。旧槽销毁并新建同 ID 槽位时，`:to` 引用变化触发 Vue Teleport `moveTeleport`；有 stash 兜底时不使用 `disabled` 先内联渲染再移动。

2. **依赖包源头修复元素搬移与生命周期清理（nexum-ai 1.3.3）**
   根因直接修在 `nexum-ai` 源码并随 `nexum-ai@1.3.3` 消费，应用侧继续使用原生 `<nexum-chat>`：
   - `web-component.tsx`：`disconnectedCallback` 延迟到微任务执行 `teardown`，同任务内重新连接（Teleport 搬移）直接复用已挂载实例；`adapter` 同引用赋值不再重新 `mount`。
   - `chat-surface.tsx`：新增 `createSurfaceLifecycleTokens()`，组件 `onCleanup` 时 `invalidate()`，`isCurrent` 要求令牌仍有效，使卸载后晚到的 `initialize`/`connectEvents` 提前退出，不再建立僵尸 SSE 或触发重连。
   - `nexum-client` `consumeEventStream`：`try/finally` 中 `reader.cancel()` 并 `releaseLock()`，消费者提前退出立即关闭底层流。

3. **延迟遮罩与局部 `inert`**
   快速会话切换保留旧目标与旧挂载槽，150ms 后才显示加载遮罩；store 已缓存的会话元数据在微任务内激活，用户看不到遮罩闪烁。工作区切换仅在本页自有前台目标切换时保留旧聊天到遮罩下，并用 `inert` 禁止指针、键盘焦点和辅助技术操作，防止误发到旧工作区；外部目标（如快速会话）进入工作区加载时仍先清理。

## Risks

- 延迟清理若在组件真实卸载后立刻插入新页面但不同 key，旧 entry 已被 Vue 卸载时 `isConnected` 为 false，微任务正常销毁，不泄漏 SSE。
- 遮罩期间旧聊天保留在 DOM 但不可交互，满足前台只有一份可交互聊天实例的要求。
