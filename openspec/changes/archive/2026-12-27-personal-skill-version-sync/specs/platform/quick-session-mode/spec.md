## ADDED Requirements

### Requirement: Quick session re-entry uses the user Skill version

系统 SHALL 在快速会话重新进入时使用当前用户个人 Skill 版本判断是否同步；版本相同时 SHALL 快速提供聊天能力，不因重复进入而等待 Runtime。

#### Scenario: Reopen a session without Skill changes
- **WHEN** 用户离开后重新打开会话，且会话版本与当前用户版本一致
- **THEN** 页面不重复同步，聊天和会话列表均可正常加载

#### Scenario: Reopen after a Skill change
- **WHEN** 用户离开后重新打开会话，且用户版本已递增
- **THEN** 页面显示可恢复的同步进行状态，成功后加载聊天，失败后保留会话并提供重试
