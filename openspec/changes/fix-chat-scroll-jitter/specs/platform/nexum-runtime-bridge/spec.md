# Spec Delta

## MODIFIED Requirements

### Requirement: Chat Surface uses the Nexum protocol boundary

系统 SHALL 提供符合 Nexum Chat Protocol 的历史、状态、消息、权限交互和事件订阅能力，前端不得依赖本地内存重建 Agent 会话状态；跨路由重新进入 SHALL 复用已绑定的 Session 并从 Runtime 持久化边界恢复。聊天消息区 SHALL 允许用户稳定上滑查看历史，用户主动离开底部后，实时消息或消息布局变化不得把阅读位置强制拉回底部。

#### Scenario: Send message through the bound session
- **WHEN** 用户向当前轮次发送消息
- **THEN** 系统将消息提交到绑定 Session，并返回可观察的运行接受状态

#### Scenario: Load persisted message history
- **WHEN** 用户请求当前轮次的历史消息
- **THEN** 系统返回 Nexum 持久化的分页消息及快照标识

#### Scenario: Rehydrate after route switching
- **WHEN** 用户离开后重新进入同一个项目工作区会话或快速会话
- **THEN** 系统读取原绑定 Session 的状态和历史，不创建新的平台会话或 Runtime Session

#### Scenario: Scroll upward while new content arrives
- **WHEN** 用户在聊天消息区向上滚动离开底部，且 Runtime 同时追加消息或更新流式内容
- **THEN** 聊天消息区继续响应上滑并保持用户当前阅读位置，不出现上下往返跳动，也不自动回到底部

#### Scenario: Return to the bottom
- **WHEN** 用户主动滚回聊天消息区底部
- **THEN** Chat Surface 恢复跟随最新消息的行为，后续追加内容出现在可视区域底部
