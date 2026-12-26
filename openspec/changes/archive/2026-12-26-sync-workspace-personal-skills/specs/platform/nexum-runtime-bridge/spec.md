# Spec Delta

## MODIFIED Requirements

### Requirement: Personal Session Skill synchronization is fingerprint guarded

系统 SHALL 为每个快速会话和项目工作区会话保存最近成功同步的个人 Skill 集合指纹及名称快照；进入或恢复活动会话时指纹一致 SHALL 跳过 Runtime 变更，指纹不一致 SHALL 执行个人来源对账后再提供会话能力。

#### Scenario: Matching fingerprints skip Runtime mutation

- **WHEN** 用户进入快速会话或项目工作区会话，且保存的个人 Skill 指纹与当前用户个人库指纹一致
- **THEN** 平台不调用 Runtime 清理或注册接口，并继续提供当前会话

#### Scenario: Changed fingerprints trigger replacement

- **WHEN** 用户进入快速会话或项目工作区会话，且保存的个人 Skill 指纹为空或与当前个人库指纹不一致
- **THEN** 平台执行个人来源对账，并在成功后保存新的指纹和名称快照

#### Scenario: Workspace session entry exposes synchronized personal Skills

- **WHEN** 用户打开一个可访问的活动项目工作区会话，且个人 Skill 同步成功
- **THEN** 当前会话的 Skill 建议同时包含当前用户个人 Skill 与已有全局/项目 Skill

### Requirement: Failed personal synchronization remains retryable

系统 SHALL 仅在个人 Skill 对账、工作区清理和状态持久化前置步骤完整成功后更新快速会话或项目工作区会话的指纹与名称快照；Runtime 操作或本地清理失败时 SHALL 保留旧状态并返回稳定可重试错误。

#### Scenario: Runtime failure does not acknowledge the new version

- **WHEN** 快速会话或项目工作区会话的个人 Skill 添加或停用请求被 Runtime 拒绝或超时
- **THEN** 平台不记录新指纹或名称快照，下一次进入会话仍会尝试同步

#### Scenario: Repeated synchronization is idempotent

- **WHEN** 同一快速会话或项目工作区会话并发或重复执行相同个人 Skill 指纹同步
- **THEN** 最终只保留该指纹对应的个人 Skill 集合，不产生重复启用或版本回退

#### Scenario: Workspace synchronization failure keeps chat recoverable

- **WHEN** 项目工作区会话的个人 Skill 同步失败
- **THEN** 页面在同步成功前不挂载可交互聊天，显示稳定错误并提供重试入口，且不会伪造已同步状态

## ADDED Requirements

### Requirement: Workspace personal Skill synchronization is tenant-scoped

项目工作区个人 Skill 同步 SHALL 只允许当前已认证用户访问其当前平台下的目标工作区会话，并 SHALL 使用服务端解析的工作区目录，禁止调用方提交 Runtime Session ID、物理路径或个人 Skill 列表覆盖服务端状态。

#### Scenario: Authorized workspace synchronization

- **WHEN** 已认证用户请求同步自己当前平台下的活动项目工作区会话
- **THEN** 平台按工作区绑定的 Runtime Session 和服务端工作区目录同步当前用户个人库，并返回同步指纹结果

#### Scenario: Foreign workspace synchronization is rejected

- **WHEN** 用户请求其他平台、其他工作区或已归档工作区的个人 Skill 同步
- **THEN** 平台返回稳定的未找到、无权限或归档错误，不调用 Runtime 且不改变任何个人 Skill 快照

#### Scenario: Empty personal library clears only personal entries

- **WHEN** 当前用户个人库为空且项目工作区会话存在上一轮平台登记的个人 Skill
- **THEN** 平台停用上一轮个人 Skill，保留项目模板和其他来源 Skill，并记录空集合对应的新指纹
