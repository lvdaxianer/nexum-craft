# Spec Delta

## MODIFIED Requirements

### Requirement: Chat Surface uses the Nexum protocol boundary

系统 SHALL 提供符合 Nexum Chat Protocol 的历史、状态、消息、权限交互和事件订阅能力，前端不得依赖本地内存重建 Agent 会话状态；跨路由重新进入 SHALL 复用已绑定的 Session 并从 Runtime 持久化边界恢复。

#### Scenario: Send message through the bound session
- **WHEN** 用户向当前轮次发送消息
- **THEN** 系统将消息提交到绑定 Session，并返回可观察的运行接受状态

#### Scenario: Load persisted message history
- **WHEN** 用户请求当前轮次的历史消息
- **THEN** 系统返回 Nexum 持久化的分页消息及快照标识

#### Scenario: Rehydrate after route switching
- **WHEN** 用户离开后重新进入同一个项目工作区会话或快速会话
- **THEN** 系统读取原绑定 Session 的状态和历史，不创建新的平台会话或 Runtime Session

### Requirement: Personal Session Skill synchronization is fingerprint guarded

系统 SHALL 为每个快速会话和项目工作区会话保存最近成功同步的个人 Skill 集合指纹及名称快照；进入或恢复活动会话时指纹一致 SHALL 跳过 Runtime 变更，指纹不一致 SHALL 执行个人来源对账，并且该对账不得阻塞已持久化历史、状态和任务进度的读取。

#### Scenario: Matching fingerprints skip Runtime mutation
- **WHEN** Session 保存的个人 Skill 指纹与当前用户个人库指纹一致
- **THEN** 平台不调用 Runtime 清理或注册接口，并继续提供当前会话

#### Scenario: Changed fingerprints trigger replacement
- **WHEN** Session 指纹为空或与当前个人库指纹不一致
- **THEN** 平台执行个人来源对账，并在成功后保存新的指纹和名称快照；对账期间仍可查看已持久化的会话内容

#### Scenario: Workspace session entry exposes synchronized personal Skills
- **WHEN** 用户打开一个可访问的活动项目工作区会话，且个人 Skill 同步成功
- **THEN** 当前会话的 Skill 建议同时包含当前用户个人 Skill 与已有全局/项目 Skill

### Requirement: Failed personal synchronization remains retryable

系统 SHALL 仅在个人 Skill 对账、工作区清理和状态持久化前置步骤完整成功后更新 Session 指纹与名称快照；Runtime 操作或本地清理失败时 SHALL 保留旧状态并返回稳定可重试错误，且不得阻止用户查看已有历史或已接受任务的进度。

#### Scenario: Runtime failure does not acknowledge the new version
- **WHEN** 个人 Skill 添加或停用请求被 Runtime 拒绝或超时
- **THEN** 平台不记录新指纹或名称快照，下一次进入会话仍会尝试同步

#### Scenario: Repeated synchronization is idempotent
- **WHEN** 同一 Session 并发或重复执行相同个人 Skill 指纹同步
- **THEN** 最终只保留该指纹对应的个人 Skill 集合，不产生重复启用或版本回退

#### Scenario: Workspace synchronization failure keeps chat recoverable
- **WHEN** 项目工作区会话的个人 Skill 同步失败
- **THEN** 页面保留已加载的聊天历史和会话上下文，显示稳定错误并提供重试入口；不得伪造已同步状态或取消 Runtime 中已经运行的任务
