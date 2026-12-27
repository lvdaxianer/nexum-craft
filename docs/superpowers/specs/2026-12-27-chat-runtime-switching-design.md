# 项目与会话平滑切换设计

## 目标

项目工作区会话和快速会话之间切换时，前端只保留一个 Chat Surface。离开旧目标时关闭浏览器侧旧 SSE，但不取消 Runtime 任务；重新进入时使用原 Session ID 恢复状态、历史和后续事件。个人 Skill 版本/指纹同步独立执行，不阻塞聊天历史和任务状态展示。

## 现状问题

当前 `SessionModePage`/`SessionChatPane` 和 `SessionWorkbenchPage` 各自创建 `AgentChatSurface`。切换路由会销毁旧组件并重新创建 adapter，工作区页还要等待 Skill 同步成功后才挂载聊天；`AgentChatSurface` 通过 `:key="sessionId"` 重建原生元素，且在挂载后才注册自定义元素。这些边界会导致旧 SSE、异步结果和新页面初始化互相干扰。

## 设计

- 在 `PlatformLayout` 外层常驻 `SessionRuntimeHost`，页面只提供当前聊天 slot 和目标注册信息。
- 新增 runtime registry，使用 `quick:<sessionId>` / `workspace:<workspaceId>` 作为稳定目标键，记录解析后的 Runtime session、adapter、标题、只读状态和同步状态。
- `AgentChatSurface` 使用稳定的 adapter proxy；proxy 只把调用转发给当前目标，目标为空时拒绝请求。
- 目标切换使用 lifecycle token：先 teardown 旧目标，再激活新目标；旧历史/状态/事件结果如果 token 不匹配则丢弃。
- 移除按 session ID 的 DOM 重建，提前注册自定义元素，让 session ID 变化驱动 Nexum Chat Surface 自己的 hydrate/abort/reconnect 生命周期。
- 绑定解析成功后立即显示聊天历史；个人 Skill fingerprint/version reconcile 作为独立后台流程，失败保留历史和任务进度并提供重试。
- 不修改后端 API、Runtime 数据库结构或任务取消语义，不使用数据库写锁包住 SSE。

## 验收

验证 `workspace A → quick B → workspace C → quick B → workspace A`：前台最多一条聊天 SSE；切换不取消后台任务；返回后消息和状态恢复；不存在永久 loading、消息空白、旧请求覆盖新目标或 Skill 同步失败阻塞聊天。

完整的行为规格、技术设计、任务分解和验证要求见同一变更下的 `openspec/changes/chat-runtime-switching/`。
