# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime switching has recoverable loading and error states

系统 SHALL 将目标解析、状态/历史恢复、事件连接和 Skill 同步错误分别表达；单个同步或事件连接失败不得把页面永久留在无操作的加载状态，用户 SHALL 能够看到当前会话已有历史并触发重试。对当前已选目标的再次选择 SHALL 重新触发恢复流程。会话切换期间 SHALL 保持稳定的聊天挂载槽和单一前台 Chat Surface；新目标成功解析后才成为活动目标，旧目标的异步结果不得通过销毁/重建竞态阻塞新目标。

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
