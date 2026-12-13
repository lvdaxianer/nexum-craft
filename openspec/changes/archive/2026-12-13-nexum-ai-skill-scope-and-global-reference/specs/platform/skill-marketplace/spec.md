# Spec Delta

## MODIFIED Requirements

### Requirement: Review gates operational and publication state

系统 SHALL 要求 Skill 版本先完成审核，只有审核通过的当前版本才允许启用、发布或引用为 Runtime Global Skill；驳回版本 SHALL 保持不可用，且切换当前版本不得绕过审核。引用全局不要求发布为公共 Skill。

#### Scenario: Approving a resource enables later state changes

- **WHEN** 有审核权限的管理员审核通过待审核 Skill 版本
- **THEN** 版本变为已审核且保留停用、下架、未引用全局的初始状态，并允许在被选为当前版本后执行后续状态操作

#### Scenario: Unreviewed resource cannot be enabled or published

- **WHEN** 调用方尝试启用或发布待审核、驳回的 Skill 版本
- **THEN** 系统返回稳定业务拒绝错误且当前 Skill、Runtime 和全局引用状态不变

#### Scenario: Disabling automatically takes a resource offline

- **WHEN** 管理员停用当前已启用的 Skill
- **THEN** 系统将其发布状态改为下架，且如果资源已引用全局则先成功取消 Runtime 全局引用，资源不再作为公共可用 Skill 返回

## ADDED Requirements

### Requirement: Global reference does not require publication

系统 SHALL 允许当前版本已审核通过且已启用但仍处于下架状态的 Skill 被引用到 Runtime Global Registry；发布状态只控制公共目录可见性。

#### Scenario: Offline enabled resource can be referenced globally

- **WHEN** 当前 Skill 已审核通过、已启用、未发布且管理员执行引用全局
- **THEN** 系统允许 Runtime 全局注册，不改变 Skill 的下架状态

### Requirement: Review and state changes are authorized, globally consistent, and auditable

系统 SHALL 对上传、版本审核、当前版本切换、启停、发布、下架、全局引用、取消全局和删除执行服务端权限校验，并为成功和业务拒绝的关键变更记录操作者、目标逻辑 Skill、目标版本、动作、结果和 trace ID；日志和响应不得包含文件内容、令牌或敏感凭据。

#### Scenario: Unauthorized state change is denied

- **WHEN** 已认证用户没有 Skill 管理或审核权限而调用任一 Skill 写接口
- **THEN** 系统返回 `403` 且不改变 Skill 资源、版本、Runtime 或全局引用状态

#### Scenario: Approved state change is auditable

- **WHEN** 管理员成功审核、切换当前版本、启用、停用、发布、下架、引用全局或取消全局 Skill
- **THEN** 系统保存包含操作者、逻辑 Skill ID、版本号、动作、结果和 trace ID 的审计记录

#### Scenario: Failed Runtime mutation is not persisted as successful

- **WHEN** Runtime 全局注册或注销失败
- **THEN** 平台不保存对应的成功状态，并返回可诊断但不泄露内部路径和响应正文的错误

### Requirement: Deletion is explicit, recoverable, and cannot leave a global registration

系统 SHALL 只允许已停用且已下架的逻辑 Skill 被删除；删除必须经过明确确认对应的 API 调用，且已引用全局的 Skill 必须先成功取消 Runtime 引用。成功后逻辑 Skill 与其版本不再出现在列表中，同时保留审计记录、版本快照、关联文件和场景模板引用。

#### Scenario: Enabled, public, or globally referenced resource cannot be deleted prematurely

- **WHEN** 调用方删除已启用、仍为公共状态或无法取消 Runtime 全局引用的 Skill
- **THEN** 系统返回业务拒绝错误且逻辑 Skill、版本、文件、Runtime 和全局引用状态保持不变

#### Scenario: Disabled offline resource is deleted after global cleanup

- **WHEN** 管理员删除已停用、已下架且未引用全局的 Skill
- **THEN** 系统将逻辑 Skill 标记为已删除，从后续列表和可选项查询中排除该 Skill，同时保留版本记录、ZIP 文件和场景模板关联

#### Scenario: Delete failure does not hide a resource prematurely

- **WHEN** 已停用且已下架的 Skill 仍被场景模板引用，或逻辑删除的持久化事务失败
- **THEN** 成功删除时场景模板引用保持有效且不触发外键冲突；持久化失败时系统返回失败结果，逻辑 Skill、版本、文件和模板关联保持可追踪状态

### Requirement: Skill listing exposes global reference state

系统 SHALL 在 Skill 广场列表和状态变更响应中返回逻辑 Skill 当前是否已引用 Runtime Global，并保持该状态与成功的引用或取消操作一致。

#### Scenario: Reviewed card shows global state

- **WHEN** 管理员查询已审核 Skill 列表
- **THEN** 每个逻辑 Skill 摘要包含 `globalReferenced` 状态，前端可据此显示“引用全局”或“取消全局”

