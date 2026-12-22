# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime can replace only personal Session Skills

系统 SHALL 通过受控 Runtime 边界对账目标 Session 的个人来源 Skill 集合；对账 SHALL 使用 Runtime 支持的 Session Skill 添加和停用接口，仅处理平台上一轮成功登记的个人 Skill，不得删除项目模板或其他来源 Skill。

#### Scenario: Personal Skill replacement removes stale entries
- **WHEN** 当前 Session 的个人 Skill 集合与用户个人库相比有已删除或改名的 Skill
- **THEN** 平台停用上一轮成功登记但不在当前集合中的个人 Skill，并添加当前集合，项目模板和其他来源 Skill 保持可用

#### Scenario: Empty personal library clears personal entries
- **WHEN** 用户个人库为空且 Session 存在平台上一轮登记的个人 Skill
- **THEN** 平台停用所有上一轮登记的个人 Skill，且不影响项目模板 Skill

### Requirement: Personal Session Skill synchronization is fingerprint guarded

系统 SHALL 为每个 Session 保存最近成功同步的个人 Skill 集合指纹及名称快照；进入会话时指纹一致 SHALL 跳过 Runtime 变更，指纹不一致 SHALL 执行个人来源对账。

#### Scenario: Matching fingerprints skip Runtime mutation
- **WHEN** Session 保存的个人 Skill 指纹与当前用户个人库指纹一致
- **THEN** 平台不调用 Runtime 清理或注册接口，并继续提供当前会话

#### Scenario: Changed fingerprints trigger replacement
- **WHEN** Session 指纹为空或与当前个人库指纹不一致
- **THEN** 平台执行个人来源对账，并在成功后保存新的指纹和名称快照

### Requirement: Failed personal synchronization remains retryable

系统 SHALL 仅在个人 Skill 对账、工作区清理和状态持久化前置步骤完整成功后更新 Session 指纹与名称快照；Runtime 操作或本地清理失败时 SHALL 保留旧状态并返回稳定可重试错误。

#### Scenario: Runtime failure does not acknowledge the new version
- **WHEN** 个人 Skill 添加或停用请求被 Runtime 拒绝或超时
- **THEN** 平台不记录新指纹或名称快照，下一次进入会话仍会尝试同步

#### Scenario: Repeated synchronization is idempotent
- **WHEN** 同一 Session 并发或重复执行相同个人 Skill 指纹同步
- **THEN** 最终只保留该指纹对应的个人 Skill 集合，不产生重复启用或版本回退
