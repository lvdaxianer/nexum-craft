# Spec Delta

## MODIFIED Requirements

### Requirement: Entering a session reconciles personal Skills

系统 SHALL 在用户进入、恢复或切换到一个可访问的活动快速会话时读取当前用户个人 Skill 版本，并与会话最近成功同步版本比较；版本不一致时 SHALL 展示明确的手动同步入口，但 SHALL NOT 自动启动个人 Skill 替换。聊天历史、会话状态和后台任务进度 SHALL 可先恢复，不得因版本查询或等待用户操作而丢失或隐藏已有会话内容。

#### Scenario: Session entry with unchanged personal Skills
- **WHEN** 用户进入活动快速会话且会话版本与当前用户版本一致
- **THEN** 页面不显示待同步提示、不调用个人 Skill 同步接口，聊天会话继续正常加载

#### Scenario: Session entry with updated personal Skills
- **WHEN** 用户进入活动快速会话且会话版本为空或与当前用户版本不一致
- **THEN** 页面先恢复会话历史和状态，再显示可操作的“立即同步”入口；在用户点击前不得调用个人 Skill 同步接口

#### Scenario: Version query fails
- **WHEN** 进入快速会话时当前用户个人 Skill 版本查询失败
- **THEN** 页面保留会话内容和聊天能力，显示可理解的查询失败反馈并提供重试入口，不伪造已同步状态

### Requirement: Quick session re-entry uses the user Skill version

系统 SHALL 在快速会话重新进入或切换时使用当前用户个人 Skill 版本判断是否需要同步；版本相同时 SHALL 立即提供聊天能力且不调用 Runtime 变更接口；版本不同时 SHALL 展示可恢复的手动同步入口，并 SHALL 仅在用户明确触发后调用同步接口。

#### Scenario: Reopen a session without Skill changes
- **WHEN** 用户离开后重新打开会话，且会话版本与当前用户版本一致
- **THEN** 页面复用原会话标识，立即恢复聊天历史和状态，不重复同步且不显示同步按钮

#### Scenario: Reopen after a Skill change
- **WHEN** 用户离开后重新打开会话，且用户版本已递增或会话从未记录成功版本
- **THEN** 页面先恢复聊天历史和任务状态，再显示“立即同步”入口；用户未点击前不发起同步

#### Scenario: Manual sync succeeds after re-entry
- **WHEN** 用户点击“立即同步”且个人 Skill 同步成功
- **THEN** 页面更新会话的已同步版本和 Skill 快照信息，清除待同步提示并继续保留当前聊天上下文
