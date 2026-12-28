# Spec Delta

## ADDED Requirements

### Requirement: Re-entering a quick session can be explicitly retried
系统 SHALL 让用户对当前已选中的快速会话再次执行恢复，并在恢复失败或超时时保留会话上下文、显示可理解的失败状态和重试入口。

#### Scenario: Select the already active session again
- **WHEN** 用户再次点击当前已选中的活动快速会话
- **THEN** 系统重新加载该会话的历史和运行状态，不创建新的平台会话或 Runtime Session

#### Scenario: Quick session recovery fails
- **WHEN** 历史、状态或聊天运行时恢复失败
- **THEN** 页面保留会话标题和当前选择，显示失败原因及“重试”操作，不显示永久空白聊天区域

### Requirement: Continuing a quick session uses current platform model credentials
系统 SHALL 在活动快速会话发送新的 prompt 前使用当前平台已启用的模型配置同步 Runtime 凭据，并 SHALL 保留原快速会话及其历史。

#### Scenario: Existing session follows a rotated model key
- **WHEN** 平台模型 Key 已更新且用户向已有快速会话发送新的 prompt
- **THEN** Runtime 使用当前模型配置继续处理该原会话，平台会话 ID、Runtime Session ID 和历史消息均保持不变

#### Scenario: Model synchronization fails
- **WHEN** 当前模型不存在、未启用或 Runtime 模型同步失败
- **THEN** 系统返回稳定的可重试错误，不删除或替换原会话，且用户仍可查看已持久化历史
