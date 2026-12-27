# Design

## Context

See `proposal.md` for the motivation and behavior contract. 当前平台布局已经常驻 `SessionFocusDock`，但聊天组件仍由 `SessionModePage` 和 `SessionWorkbenchPage` 分别拥有：快速会话通过 `SessionChatPane` 清空并重建 adapter，工作区页面则在个人 Skill 同步成功后才挂载 `AgentChatSurface`。`AgentChatSurface` 还通过 `:key="sessionId"` 重建原生元素，并在 `onMounted` 之后才注册自定义元素。

Nexum Chat Surface 自身已经具备按 session ID 取消旧流、用生命周期标识丢弃旧结果、加载 state/history 后建立事件流的能力。设计目标是保留这条能力链，只把它从路由组件生命周期中解耦出来。

## Goals / Non-Goals

**Goals:**

- 在认证平台布局内持有一个稳定的聊天运行时和一个稳定的自定义聊天元素。
- 支持快速会话和项目工作区会话使用同一前台运行时切换。
- 切换目标时只停止浏览器前台 SSE/读取，不取消 Runtime 任务。
- 返回原目标时用原 Session 恢复历史、状态、权限交互和事件序号。
- 让个人 Skill 指纹/版本同步独立运行，不能阻塞历史和状态恢复。
- 为目标切换、旧结果隔离、连接释放和消息恢复提供可重复的自动化证据。

**Non-Goals:**

- 不修改 Runtime 数据库结构、任务执行模型或公共后端 API。
- 不让浏览器同时保持多个前台聊天 SSE；监控 Dock 的有界后台订阅不属于聊天运行时。
- 不把所有历史消息复制到本地 store 作为第二份事实来源。
- 不改变个人 Skill 版本递增和成功同步指纹持久化语义。

## Decisions

### 1. 布局层持有 `SessionRuntimeHost`

在 `PlatformLayout` 的 `RouterView` 外新增 `SessionRuntimeHost`。它持有一个稳定的 `AgentChatSurface`，并通过 `SessionRuntimeSlot` 把聊天区域传送到当前项目页或会话页的聊天容器。页面只提供 slot 和注册/注销目标，不再拥有聊天连接。

选择布局层而不是 `KeepAlive` 的原因是保持单实例、单连接和明确的释放边界；`KeepAlive` 会缓存多个页面实例，容易把旧 SSE、旧 watcher 和旧 adapter 一起保留下来。选择 Teleport 而不是把聊天渲染成全局浮层，是为了保留项目页和快速会话页现有的布局、标题、只读面板与响应式行为。

### 2. `SessionRuntimeRegistry` 管理目标，稳定 proxy 转发请求

新增轻量 runtime registry/composable，目标键采用 `quick:<platformSessionId>` 或 `workspace:<workspaceId>`。每个目标记录解析后的 Runtime session ID、完整包装后的 adapter、标题、只读状态和 Skill 同步展示状态。registry 只保存可复用的目标元数据，不保存第二份消息事实。

`SessionRuntimeHost` 只把一个稳定 `ChatProtocolAdapter` proxy 传给 `AgentChatSurface`。proxy 的方法调用转发到当前目标 adapter；切换目标时先解除旧目标，再设置新 adapter 和新 session ID。目标为空时 proxy 不执行请求，Chat Surface 收到空 session ID 后触发自身 abort/清理逻辑。

页面继续负责已有的 session binding 和标题/源准备请求，binding 成功后立即注册 workspace 目标；快速会话在 session 元数据可用后立即注册 quick 目标。这样不会为了复用 UI 而重复请求或让 host 猜测 workspace binding。

### 3. 切换采用生命周期 token 和显式停用

每次 `activate(target)` 生成递增 lifecycle token，并在 host 内按以下顺序处理：

1. 取消旧目标的前台订阅/读取并清除旧 target。
2. 递增 token，绑定新 adapter。
3. 设置新 session ID，交给 Nexum Chat Surface 执行 state/history hydrate 和事件订阅。
4. 只有 token、target key 和 session ID 都仍匹配时，才接受异步结果或更新 UI。

路由离开所有会话页面时调用 `deactivate`，只清理浏览器连接；不调用 archive、cancel task 或删除接口。重新进入同一目标时复用平台绑定的 Session ID，由 Runtime 的持久化历史和 `afterSequence` 机制恢复。

### 4. 自定义元素保持稳定并提前注册

`AgentChatSurface` 在模块加载/组件 setup 阶段确保 `defineChatSurfaceElement()` 已执行，避免模板首次渲染时元素尚未升级而丢失 `.adapter` 属性。移除按 session ID 重建元素的 `:key`，保持同一 DOM 元素，通过 `session-id` 变化触发 Nexum Chat Surface 的内置生命周期；adapter proxy 保持稳定，避免因 wrapper identity 变化产生额外初始化。

### 5. Skill 同步与聊天恢复并行

项目页和快速会话页先完成 session 元数据/绑定并注册目标，再单独启动个人 Skill fingerprint/version reconcile。同步状态只通过 composer disabled hint、页面状态条和重试入口表达；同步失败不会撤销已注册目标，不清空消息，不伪造成功指纹。相同 fingerprint/version 直接跳过 Runtime mutation。

这保持现有后端同步接口和原子版本语义，前端只改变等待关系：状态/历史恢复是聊天可用性的前置，Skill 对账是能力更新的独立流程。

### 6. 过渡和错误状态保持可操作

路由页面可以继续使用现有视觉过渡，但 host 在页面 slot 暂时不存在时隐藏聊天内容并保留 runtime，不销毁 Chat Surface。slot 恢复后重新显示当前目标。历史/状态加载完成而事件连接失败时显示可重试连接状态；历史请求失败时保留明确错误与重试入口，禁止永久 spinner 或回退创建新 Session。

## Risks / Trade-offs

- [Teleport 目标在路由过渡期间短暂不存在] → `SessionRuntimeHost` 保持挂载并监听 slot 可用性；切换过渡不重建 Chat Surface，slot 恢复后继续显示当前目标。
- [动态 adapter wrapper 捕获旧 workspace/session] → registry 在目标激活时一次性构造完整 wrapper，proxy 只转发当前目标；任何回调都通过 target key 和 lifecycle 校验。
- [旧 SSE 未及时关闭] → 切换和 deactivate 走同一显式 teardown；增加 adapter 订阅关闭的单元测试和浏览器 Network 验收，限制前台流数量为 1。
- [Skill 同步失败后用户误以为技能已更新] → 保留 fingerprint 未确认状态，在 UI 显示失败和重试；仅服务端成功响应后才进入 success。
- [移除页面级聊天渲染导致既有只读/加载状态回归] → 页面仍保留 metadata、archived 和 loading 状态；runtime host 只负责可交互聊天区域，针对 quick/workspace 的页面集成测试覆盖这些状态。

## Migration Plan

1. 先新增 registry、stable adapter proxy、slot/host 生命周期单元测试，再接入 `AgentChatSurface` 的稳定元素行为。
2. 将快速会话页改为注册 quick target，将工作区页改为 binding 成功后注册 workspace target，并把 Skill 同步改为并行后台流程。
3. 在布局层挂载 host，移除页面内直接创建 `AgentChatSurface` 的路径，保留旧页面的错误/归档/重试 UI。
4. 运行 frontend 单元、类型检查、构建和 Playwright 路由/Network 验证；若回归，回滚页面注册接入，registry/host 可以作为独立无效路径移除，不涉及数据库迁移。
