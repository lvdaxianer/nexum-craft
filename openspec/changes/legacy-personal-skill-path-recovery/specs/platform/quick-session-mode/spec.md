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

#### Scenario: Legacy pending workspace is recoverable for personal Skill synchronization
- **WHEN** 快速会话仍保存 `_pending/...` 路径，且按 workspace ID 计算的受控 `_sessions/<workspaceId>` 目录真实存在并不是符号链接
- **THEN** 个人 Skill 同步使用该受控目录完成物化和 Runtime 对账，不因遗留路径记录返回路径越界错误

#### Scenario: Missing managed workspace remains rejected
- **WHEN** 快速会话仍保存 `_pending/...` 路径，但按 workspace ID 计算的受控目录不存在、不可用或是符号链接
- **THEN** 个人 Skill 同步返回稳定的路径边界错误，不接受 `_pending` 或其他任意路径作为物化目标
