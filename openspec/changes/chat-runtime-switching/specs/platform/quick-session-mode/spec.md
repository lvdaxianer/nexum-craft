# Spec Delta

## MODIFIED Requirements

### Requirement: Entering a session reconciles personal Skills

系统 SHALL 在用户进入或恢复一个可访问的活动会话时比较当前用户个人 Skill 指纹与会话已同步指纹，并在需要时启动个人 Skill 替换；聊天历史、会话状态和后台任务进度 SHALL 可先恢复，不得因 Skill 对账尚未完成而丢失或隐藏已有会话内容。

#### Scenario: Session entry with unchanged personal Skills
- **WHEN** 用户进入活动会话且两个指纹一致
- **THEN** 页面不重复同步 Skill，聊天会话继续正常加载

#### Scenario: Session entry with updated personal Skills
- **WHEN** 用户进入活动会话且个人 Skill 指纹发生变化
- **THEN** 页面先恢复会话历史和状态，同时显示可恢复的 Skill 同步进行状态；同步成功后更新会话能力，失败后保留历史并提供重试

### Requirement: Session entry exposes recoverable Skill synchronization failure

系统 SHALL 在个人 Skill 同步失败时保留会话和用户当前操作上下文，显示稳定错误和重试入口，不得伪造“已同步”状态或阻止用户查看已持久化聊天内容。

#### Scenario: Synchronization failure can be retried
- **WHEN** Runtime 不可用或个人 Skill 替换失败
- **THEN** 页面显示失败状态，保留会话可重新进入或重试，且下一次尝试仍使用未确认的新指纹

### Requirement: Quick session re-entry uses the user Skill version

系统 SHALL 在快速会话重新进入时使用当前用户个人 Skill 版本判断是否同步；版本相同时 SHALL 快速提供聊天能力，不因重复进入而等待 Runtime；版本不同时 SHALL 在后台执行一次可重试同步。

#### Scenario: Reopen a session without Skill changes
- **WHEN** 用户离开后重新打开会话，且会话版本与当前用户版本一致
- **THEN** 页面复用原会话标识，立即恢复聊天历史和状态，不重复同步

#### Scenario: Reopen after a Skill change
- **WHEN** 用户离开后重新打开会话，且用户版本已递增
- **THEN** 页面先恢复聊天历史和任务状态，再显示同步进行状态；同步失败时仍可查看会话并提供重试
