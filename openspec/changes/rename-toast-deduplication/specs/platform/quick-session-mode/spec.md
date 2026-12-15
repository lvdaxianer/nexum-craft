# Spec Delta

## MODIFIED Requirements

### Requirement: Sessions support automatic and manual titles

系统 SHALL 创建初始标题“新会话”；首条消息完成后可以生成标题；用户手动重命名后，自动标题 SHALL NOT 覆盖手工标题。重命名成功反馈 SHALL 仅在持久化成功后由一个界面层发出一次。

#### Scenario: Rename a session

- **WHEN** 用户提交非空的新标题
- **THEN** 列表、右侧聊天标题和刷新后的详情都显示新标题

#### Scenario: Rename success is reported once after persistence

- **WHEN** 重命名请求成功保存新标题
- **THEN** 用户只收到一条“会话名称已更新”成功提示，且提示出现在接口成功之后

#### Scenario: Rename failure has no false success

- **WHEN** 重命名请求失败
- **THEN** 用户只收到错误提示，不收到“会话名称已更新”成功提示，且可以保留当前会话继续重试
