# Spec Delta

## ADDED Requirements

### Requirement: Runtime can replace only personal Session Skills

系统 SHALL 通过受控 Runtime 边界一次性替换目标 Session 的个人来源 Skill 集合；替换 SHALL 清理该来源的旧 Skill 并注册请求中的当前 Skill，不得删除项目模板或其他来源 Skill。

#### Scenario: Personal Skill replacement removes stale entries
- **WHEN** 当前 Session 已有个人 Skill，而用户个人库已删除或更新其中部分 Skill
- **THEN** Runtime 只移除个人来源的旧条目并注册最新个人 Skill 集合，其他来源条目保持不变

#### Scenario: Empty personal library clears personal entries
- **WHEN** 用户个人库为空且 Session 仍存在个人来源 Skill
- **THEN** Runtime 清理所有个人来源条目并保留项目模板 Skill

### Requirement: Personal Session Skill synchronization is fingerprint guarded

系统 SHALL 为每个 Session 保存最近成功同步的个人 Skill 集合指纹；进入会话时指纹一致 SHALL 跳过 Runtime 变更，指纹不一致 SHALL 执行个人 Skill 替换。

#### Scenario: Matching fingerprints skip Runtime mutation
- **WHEN** Session 保存的个人 Skill 指纹与当前用户个人库指纹一致
- **THEN** 平台不调用 Runtime 清理或注册接口，并继续提供当前会话

#### Scenario: Changed fingerprints trigger replacement
- **WHEN** Session 指纹为空或与当前个人库指纹不一致
- **THEN** 平台执行个人来源替换，并在成功后保存新的指纹

### Requirement: Failed personal synchronization remains retryable

系统 SHALL 仅在个人 Skill 替换完整成功后更新 Session 指纹；Runtime 清理、注册或持久化失败时 SHALL 保留旧指纹并返回稳定可重试错误。

#### Scenario: Runtime failure does not acknowledge the new version
- **WHEN** 个人 Skill 替换请求被 Runtime 拒绝或超时
- **THEN** 平台不记录新指纹，下一次进入会话仍会尝试同步

#### Scenario: Repeated synchronization is idempotent
- **WHEN** 同一 Session 并发或重复执行相同个人 Skill 指纹同步
- **THEN** 最终只保留该指纹对应的个人 Skill 集合，不产生重复条目或版本回退
