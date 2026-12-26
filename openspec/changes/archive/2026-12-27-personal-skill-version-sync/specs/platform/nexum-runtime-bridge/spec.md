## ADDED Requirements

### Requirement: Personal Session Skill synchronization is user-version guarded

系统 SHALL 为快速会话和项目工作区会话保存最近一次成功同步的个人 Skill 用户版本；进入会话时 SHALL 读取当前用户版本并与会话版本比较。版本相同时 SHALL 不调用文件物化或 Runtime 变更接口；版本不同时 SHALL 使用同一版本快照执行个人来源对账。

#### Scenario: Matching user versions skip Runtime mutation
- **WHEN** 会话已保存的个人 Skill 版本等于当前用户版本
- **THEN** 同步接口快速返回 `changed=false`，不调用 Runtime 清理、注册或替换接口

#### Scenario: Different user versions trigger replacement
- **WHEN** 会话版本为空或小于当前用户版本
- **THEN** 平台在事务外完成个人 Skill 物化和 Runtime 对账，并在成功后保存当前用户版本、fingerprint 和名称快照

### Requirement: Personal Skill synchronization does not hold database locks across external calls

系统 SHALL 将个人 Skill 同步拆为短读事务、事务外文件/Runtime 操作和短写事务；Runtime 调用、文件物化和清理期间 SHALL NOT 持有会话或工作区绑定的数据库写锁。

#### Scenario: Runtime timeout leaves session metadata retryable
- **WHEN** Runtime 对账超时或失败
- **THEN** 会话不记录新的用户版本、fingerprint 或名称快照，接口返回稳定可重试错误，后续请求仍能重新同步

#### Scenario: Skill changes during synchronization are not acknowledged as current
- **WHEN** 用户版本在事务外同步期间递增
- **THEN** 短写事务拒绝把旧快照记录为当前版本，并要求下一次同步使用新版本

### Requirement: Personal synchronization response exposes the confirmed user version

同步响应 SHALL 返回 `skillVersion` 和现有 `fingerprint`；只有短写事务确认成功的版本才能作为已同步版本返回。

#### Scenario: Successful synchronization returns the confirmed version
- **WHEN** 事务外 Runtime 对账成功且短写事务确认用户版本未变化
- **THEN** 响应返回该用户版本、当前 fingerprint 和 `changed=true`
