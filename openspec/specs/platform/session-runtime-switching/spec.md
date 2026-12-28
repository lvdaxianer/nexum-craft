# platform/session-runtime-switching Specification

## Purpose
为项目工作区会话和独立快速会话提供跨路由可恢复的单一聊天运行时，使用户切换目标时不丢失持久化消息、不遗留旧 SSE，并能在返回时继续观察仍在后台运行的任务。

## Requirements

### Requirement: One active chat runtime is shared across session routes

系统 SHALL 在项目工作区会话和独立快速会话之间复用一个活动 Chat Surface；路由切换不得同时挂载两份可交互聊天实例或为同一浏览器窗口保留多个前台会话 SSE。

#### Scenario: Switch between a workspace and a quick session
- **WHEN** 用户从项目工作区会话切换到快速会话，再切回项目工作区会话
- **THEN** 前台始终只有一个聊天运行时，新目标显示在当前页面，旧目标的聊天连接被释放且后台任务不被取消

### Requirement: Leaving a session releases only the browser stream

系统 SHALL 在离开当前聊天目标或切换到另一个目标时取消旧目标的前台事件订阅和未完成读取；该操作不得取消 Runtime 中已经接受的 Agent 任务、消息持久化或执行状态。

#### Scenario: Leave a running task
- **WHEN** 用户离开一个仍处于运行中的会话
- **THEN** 浏览器旧 SSE 被关闭，Runtime 任务继续运行，监控入口仍能显示其进度

### Requirement: Re-entering a session hydrates persisted state

系统 SHALL 使用目标 session ID 重新加载持久化状态、历史消息和当前交互信息，再建立目标事件订阅；恢复过程不得创建新的平台会话或 Runtime Session。

#### Scenario: Return to a session after another route
- **WHEN** 用户离开会话后再次打开同一个会话
- **THEN** 页面显示已持久化的消息和最新任务状态，并从恢复位置继续接收后续事件

### Requirement: Stale target results cannot overwrite the active target

系统 SHALL 为每次聊天目标激活维护可校验的生命周期标识；旧目标的异步历史、状态、消息或事件结果到达时 SHALL 被丢弃，不得覆盖当前目标。

#### Scenario: Old history request finishes after switching
- **WHEN** 目标 A 的历史请求晚于目标 B 的激活完成
- **THEN** 目标 A 的结果不出现在目标 B 的聊天区域，目标 B 保持自己的状态和消息

### Requirement: Runtime switching has recoverable loading and error states

系统 SHALL 将目标解析、状态/历史恢复、事件连接和 Skill 同步错误分别表达；单个同步或事件连接失败不得把页面永久留在无操作的加载状态，用户 SHALL 能够看到当前会话已有历史并触发重试。对当前已选目标的再次选择 SHALL 重新触发恢复流程。会话切换期间 SHALL 保持稳定的聊天挂载槽和单一前台 Chat Surface；新目标成功解析后才成为活动目标，旧目标的异步结果不得通过销毁/重建竞态阻塞新目标。运行时宿主的 Teleport 目标 SHALL 绑定实际挂载槽 DOM 元素引用，路由切换替换同 ID 槽位后聊天宿主 SHALL 迁移到新槽位。Teleport 引起的瞬时断开并重新连接 SHALL NOT 销毁聊天实例、清空历史或重复发起初始历史/SSE 请求。

#### Scenario: Event reconnect temporarily fails
- **WHEN** 目标会话的事件订阅失败但状态和历史已加载
- **THEN** 页面保留已加载内容并显示可重试的连接状态，不清空消息、不创建新会话，且不显示锁定整页的全屏 Loading

#### Scenario: Re-selecting the current target
- **WHEN** 用户再次点击当前已选中的会话
- **THEN** 页面重新执行目标解析、状态/历史恢复和事件连接，不依赖 URL 参数变化

#### Scenario: Recovery is stuck or fails before content is mounted
- **WHEN** 目标恢复请求超时、失败或聊天运行时未能挂载
- **THEN** 页面停止无期限加载，保留标题和选择状态，显示恢复失败及可操作的重试入口，且聊天挂载槽不会因状态切换而永久消失

#### Scenario: Switching targets while the previous target is active
- **WHEN** 用户在旧会话仍有事件流或恢复请求时切换到新会话
- **THEN** 页面只保留一个前台聊天实例，挂载槽在切换期间持续可用，新会话成功解析后再成为活动目标，旧目标任务不被取消，旧异步结果不会覆盖新目标

#### Scenario: Cross-route back replaces the slot element
- **WHEN** 用户从快速会话切到工作区会话后通过浏览器后退返回快速会话（或反向切换）
- **THEN** 当前页面挂载槽内可见一个已连接的聊天实例并展示对应会话历史，不会遗留在已分离的旧槽位中

#### Scenario: Cached target switches within short threshold
- **WHEN** 用户快速连续点击列表中的会话且目标元数据已缓存在列表 store
- **THEN** 页面在延迟阈值内完成目标切换，不闪现全聊天区加载遮罩，旧请求不能覆盖最新选择

#### Scenario: Switching workspaces within the same workbench
- **WHEN** 用户在已激活工作区会话的工作台内切换到另一工作区并等待绑定加载
- **THEN** 挂载槽保持存在，旧聊天在遮罩下处于不可交互状态，新绑定和适配器就绪后原子替换为新工作区目标
