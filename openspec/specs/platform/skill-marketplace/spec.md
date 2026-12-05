# platform/skill-marketplace Specification

## Purpose

为平台管理员提供可持久化、可审核、可启停和可发布的 Skill 资源目录，使 Skill 包文件与其元数据、审核结果和发布状态保持一致并可追溯。

## Requirements

### Requirement: Skill resources are persisted with package metadata

系统 SHALL 持久化平台范围内的 Skill 元数据，并将 Skill 包文件保存到受平台配置管理的文件存储中；列表响应 SHALL 返回稳定资源 ID、名称、版本、描述、标签、文件摘要、审核状态、启用状态和发布状态。

#### Scenario: Upload creates a pending resource

- **WHEN** 已认证且有权限的管理员上传一个合法 Skill 包和元数据
- **THEN** 系统保存 Skill 资源与文件元数据，并以 `PENDING`、停用、下架状态返回资源

#### Scenario: Invalid package is rejected without a resource

- **WHEN** 上传文件超过限制、类型不允许、包含不安全路径或缺少必需的 `SKILL.md`
- **THEN** 系统返回稳定校验错误且不留下可见 Skill 资源或半成品元数据

### Requirement: Skill listing is separated by review state

系统 SHALL 提供有界分页的 Skill 列表查询，并支持按待审核、已审核、启用状态和发布状态筛选；待审核视图 SHALL 只包含尚未完成审核的资源，已审核视图 SHALL 包含已通过或已驳回的资源及其审核结果。

#### Scenario: Pending tab only returns pending resources

- **WHEN** 调用方查询待审核列表
- **THEN** 响应不包含已通过或已驳回的资源，并返回稳定分页信息

#### Scenario: Reviewed tab exposes rejection reason

- **WHEN** 调用方查询已审核列表且资源曾被驳回
- **THEN** 响应包含驳回状态、审核人、审核时间和安全的驳回原因

### Requirement: Review gates operational and publication state

系统 SHALL 要求 Skill 先完成审核，只有审核通过的资源才允许启用或发布为公共 Skill；驳回资源 SHALL 保持停用和下架状态。

#### Scenario: Approving a resource enables later state changes

- **WHEN** 有审核权限的管理员审核通过待审核 Skill
- **THEN** 资源变为已审核且保留停用、下架初始状态，并允许后续启用或发布操作

#### Scenario: Unreviewed resource cannot be enabled or published

- **WHEN** 调用方尝试启用或发布待审核、驳回的 Skill
- **THEN** 系统返回稳定业务拒绝错误且资源状态不变

#### Scenario: Disabling automatically takes a resource offline

- **WHEN** 管理员停用已启用的 Skill
- **THEN** 系统同时将其发布状态改为下架，且资源不再作为公共可用 Skill 返回

### Requirement: Same-name upload follows enabled-state replacement rules

系统 SHALL 在同一平台内按去除首尾空格且不区分大小写的名称判定同名；已启用的同名资源不得覆盖，未启用的同名资源允许覆盖且覆盖后必须重新审核。

#### Scenario: Enabled same-name resource rejects replacement

- **WHEN** 管理员上传与已启用 Skill 规范化名称相同的新包
- **THEN** 系统返回 `409` 名称冲突错误，原资源和原文件保持不变

#### Scenario: Disabled same-name resource is replaced

- **WHEN** 管理员上传与未启用 Skill 规范化名称相同的新包且上传校验成功
- **THEN** 系统保留资源身份、递增版本、替换文件元数据，并将资源重置为 `PENDING`、停用、下架

#### Scenario: Replacement failure preserves the old resource

- **WHEN** 同名替换在文件写入或元数据提交阶段失败
- **THEN** 系统返回失败结果，旧文件和旧资源状态仍可读取，失败文件不得成为可见资源

### Requirement: Review and state changes are authorized and auditable

系统 SHALL 对上传、审核、启停、发布、下架和删除执行服务端权限校验，并为成功和业务拒绝的关键变更记录操作者、目标资源、动作、结果和 trace ID；日志和响应不得包含文件内容、令牌或敏感凭据。

#### Scenario: Unauthorized state change is denied

- **WHEN** 已认证用户没有 Skill 管理或审核权限而调用写接口
- **THEN** 系统返回 `403` 且不改变 Skill 资源

#### Scenario: Approved state change is auditable

- **WHEN** 管理员成功审核、启用、停用、发布或下架 Skill
- **THEN** 系统保存包含操作者、资源 ID、动作、结果和 trace ID 的审计记录

### Requirement: Deletion is explicit and recoverable

系统 SHALL 只允许已停用且已下架的 Skill 被删除；删除必须经过明确确认对应的 API 调用，成功后资源不再出现在列表中，同时保留审计记录并清理关联文件。

#### Scenario: Enabled or public resource cannot be deleted

- **WHEN** 调用方删除已启用或仍为公共状态的 Skill
- **THEN** 系统返回业务拒绝错误且资源和文件保持不变

#### Scenario: Disabled offline resource is deleted

- **WHEN** 管理员删除已停用且已下架的 Skill
- **THEN** 系统完成逻辑删除、清理文件并从后续列表查询中排除该资源

#### Scenario: Delete failure does not hide a resource prematurely

- **WHEN** 关联文件清理或删除事务失败
- **THEN** 系统返回失败结果，资源保持可追踪状态并记录清理失败信息
