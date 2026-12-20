# Spec Delta

## ADDED Requirements

### Requirement: Entering a session reconciles personal Skills

系统 SHALL 在用户进入或恢复一个可访问的活动会话时，先比较当前用户个人 Skill 指纹与会话已同步指纹，并在需要时完成个人 Skill 替换后再允许会话能力继续使用。

#### Scenario: Session entry with unchanged personal Skills
- **WHEN** 用户进入活动会话且两个指纹一致
- **THEN** 页面不重复注册 Skill，聊天会话继续正常加载

#### Scenario: Session entry with updated personal Skills
- **WHEN** 用户进入活动会话且个人 Skill 指纹发生变化
- **THEN** 页面等待个人 Skill 同步成功后加载聊天能力，并显示已更新状态

### Requirement: Session entry exposes recoverable Skill synchronization failure

系统 SHALL 在个人 Skill 同步失败时保留会话和用户当前操作上下文，显示稳定错误和重试入口，不得伪造“已同步”状态。

#### Scenario: Synchronization failure can be retried
- **WHEN** Runtime 不可用或个人 Skill 替换失败
- **THEN** 页面显示失败状态，保留会话可重新进入或重试，且下一次尝试仍使用未确认的新指纹
