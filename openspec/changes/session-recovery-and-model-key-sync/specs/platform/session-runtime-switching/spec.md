# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime switching has recoverable loading and error states
系统 SHALL 将目标解析、状态/历史恢复、事件连接和 Skill 同步错误分别表达；单个同步或事件连接失败不得把页面永久留在无操作的加载状态，用户 SHALL 能够看到当前会话已有历史并触发重试。对当前已选目标的再次选择 SHALL 重新触发恢复流程。

#### Scenario: Event reconnect temporarily fails
- **WHEN** 目标会话的事件订阅失败但状态和历史已加载
- **THEN** 页面保留已加载内容并显示可重试的连接状态，不清空消息、不创建新会话

#### Scenario: Re-selecting the current target
- **WHEN** 用户再次点击当前已选中的会话
- **THEN** 页面重新执行目标解析、状态/历史恢复和事件连接，不依赖 URL 参数变化

#### Scenario: Recovery is stuck or fails before content is mounted
- **WHEN** 目标恢复请求超时、失败或聊天运行时未能挂载
- **THEN** 页面停止无期限加载，保留标题和选择状态，显示恢复失败及可操作的重试入口
