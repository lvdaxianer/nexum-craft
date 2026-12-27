# Spec Delta

## MODIFIED Requirements

### Requirement: One active chat runtime is shared across session routes

系统 SHALL 在项目工作区会话和独立快速会话之间复用一个活动 Chat Surface；路由切换不得同时挂载两份可交互聊天实例或为同一浏览器窗口保留多个前台会话 SSE。路由过渡期间聊天槽位短暂不存在或页面组件卸载时，系统 SHALL 保持当前活动目标和 Chat Surface 存活，不得仅因槽位或页面生命周期变化清空会话。

#### Scenario: Switch between a workspace and a quick session
- **WHEN** 用户从项目工作区会话切换到快速会话，再切回项目工作区会话
- **THEN** 前台始终只有一个聊天运行时，新目标显示在当前页面，旧目标的聊天连接被释放且后台任务不被取消

#### Scenario: Chat slot temporarily disappears during route transition
- **WHEN** 路由过渡使当前聊天槽位暂时从 DOM 消失
- **THEN** Chat Surface 保持挂载并保留当前目标，槽位恢复后继续显示同一会话的消息和回复，不进入永久加载状态

#### Scenario: Session page unmounts while a task is running
- **WHEN** 用户离开正在接收回复的项目或快速会话页面
- **THEN** 页面组件卸载不会清空共享聊天目标或丢弃已到达的消息，后台任务继续运行，重新进入时可以恢复历史和后续回复

### Requirement: Re-entering a session hydrates persisted state

系统 SHALL 使用目标 session ID 重新加载持久化状态、历史消息和当前交互信息，再建立目标事件订阅；恢复过程不得创建新的平台会话或 Runtime Session。目标切换或返回页面时，已加载消息 SHALL 在聊天区域可见，后续事件 SHALL 继续追加到对应目标。

#### Scenario: Return to a session after another route
- **WHEN** 用户离开会话后再次打开同一个会话
- **THEN** 页面显示已持久化的消息和最新任务状态，并从恢复位置继续接收后续事件

#### Scenario: Switch among five running sessions
- **WHEN** 至少 15 个会话同时运行且每个任务保持至少 20 分钟，用户在它们之间连续来回切换
- **THEN** 每次打开的会话都显示自己的历史消息和最新已持久化回复，不会停在无内容的加载态，且不会出现第二个前台聊天流

## ADDED Requirements

### Requirement: Long-running SSE proxy remains open without database lock coupling

系统 SHALL 对 Runtime 事件流使用仅有连接建立边界的下游 HTTP 请求，不得设置会在长任务期间触发的固定总请求超时；SSE 代理不得把数据库事务或写锁保持在事件流生命周期内。客户端断开或下游结束时，系统 SHALL 关闭对应的下游响应流并释放连接资源。

#### Scenario: A twenty-minute task continues emitting events
- **WHEN** Runtime 任务持续至少 20 分钟并间歇性发送 SSE 事件
- **THEN** 平台不会因为桥接层固定请求超时提前关闭事件流，已到达的事件持续写入客户端并推进会话检查点

#### Scenario: Client leaves a long-running session
- **WHEN** 用户切换到另一个会话导致当前浏览器 SSE 客户端断开
- **THEN** 当前代理释放下游响应流，不持有数据库事务或写锁，后台任务继续运行并可由重新进入的页面恢复
