# Spec Delta

## MODIFIED Requirements

### Requirement: Continuing a quick session uses current platform model credentials

系统 SHALL 在活动快速会话发送新的 prompt 前使用当前平台已启用的模型配置同步 Runtime 凭据，并 SHALL 保留原快速会话及其历史；该同步不得因为历史会话工作区路径与当前平台根目录不一致而误拒绝原会话。

#### Scenario: Existing session follows a rotated model key

- **WHEN** 平台模型 Key 已更新且用户向已有快速会话发送新的 prompt
- **THEN** Runtime 使用当前模型配置继续处理该原会话，平台会话 ID、Runtime Session ID 和历史消息均保持不变

#### Scenario: Legacy workspace path does not block model synchronization

- **WHEN** 已有快速会话的历史工作区路径不在当前平台根目录下，但当前会话归属和模型配置有效
- **THEN** 平台仍同步当前模型配置并允许 prompt 继续转发，不移动、删除或改写原会话工作区路径

#### Scenario: Model synchronization fails

- **WHEN** 当前模型不存在、未启用或 Runtime 模型同步失败
- **THEN** 系统返回稳定的可重试错误，不删除或替换原会话，且用户仍可查看已持久化历史
