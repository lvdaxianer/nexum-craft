# Spec Delta

## MODIFIED Requirements

### Requirement: Deletion is explicit and recoverable

系统 SHALL 只允许已停用且已下架的逻辑 Skill 被删除；删除必须经过明确确认对应的 API 调用，成功后逻辑 Skill 与其版本不再出现在列表中，同时保留审计记录、版本快照、关联文件和场景模板引用。

#### Scenario: Enabled or public resource cannot be deleted

- **WHEN** 调用方删除已启用或仍为公共状态的 Skill
- **THEN** 系统返回业务拒绝错误且逻辑 Skill、版本和文件保持不变

#### Scenario: Disabled offline resource is deleted

- **WHEN** 管理员删除已停用且已下架的 Skill
- **THEN** 系统将逻辑 Skill 标记为已删除，从后续列表和可选项查询中排除该 Skill，同时保留版本记录、ZIP 文件和场景模板关联

#### Scenario: Delete failure does not hide a resource prematurely

- **WHEN** 已停用且已下架的 Skill 仍被场景模板引用，或逻辑删除的持久化事务失败
- **THEN** 成功删除时场景模板引用保持有效且不触发外键冲突；持久化失败时系统返回失败结果，逻辑 Skill、版本、文件和模板关联保持可追踪状态
