# platform/mcp-marketplace Specification

## Purpose
为平台管理员提供可持久化、可审核、可启停且默认全局作用域的 MCP 配置目录，使已审核的外部 MCP 服务能够安全地进入 Agent 工具生态。

## Requirements

### Requirement: MCP configuration upload creates a pending version
系统 SHALL 接受合法 JSON 或 YAML MCP 配置并持久化平台级资源、不可变版本、文件摘要和安全展示元数据；上传成功的版本初始状态必须为 `PENDING`，且不得被 Runtime 或 Agent 使用。

#### Scenario: Valid configuration enters review queue
- **WHEN** 有 MCP 管理权限的管理员上传符合 schema、大小和字段限制的 JSON/YAML 配置
- **THEN** 系统返回稳定资源 ID、版本、摘要和 `PENDING` 状态，并不把该配置加入 Runtime 有效集合

#### Scenario: Invalid configuration is rejected without a resource
- **WHEN** 配置格式错误、传输类型与字段不匹配、包含不允许协议或超过大小/参数限制
- **THEN** 系统返回稳定校验错误且不留下可见资源、版本或成功审计记录

#### Scenario: Re-upload restores a soft-deleted resource
- **WHEN** 管理员重新上传与已逻辑删除 MCP 同名的合法配置
- **THEN** 系统复用原平台资源、恢复其可见性并创建递增的 `PENDING` 版本；逻辑删除记录不占用活动名称唯一名额，不因同名唯一约束返回冲突

### Requirement: MCP lifecycle is guarded by review and platform scope
系统 SHALL 将 MCP 生命周期限制为 `PENDING`、`APPROVED`、`REJECTED` 和 `DISABLED`；审核通过当前版本后自动成为平台全局有效配置，不提供项目或工作区级授权覆盖。

#### Scenario: Approval activates a current MCP globally
- **WHEN** 有审核权限的管理员批准一个待审核版本
- **THEN** 该版本变为 `APPROVED`，进入全局有效配置集合，所有 Agent 可在下一次同步后发现其工具

#### Scenario: Rejected or disabled MCP is unavailable
- **WHEN** 管理员驳回待审核版本或停用已审核 MCP
- **THEN** MCP 不再进入全局有效配置集合，新的 Agent 工具发现不能返回该 MCP

### Requirement: MCP state changes are version guarded and retry safe
系统 SHALL 对审核、启停和删除校验资源版本并拒绝过期写入；重复请求不得创建重复版本、重复激活或相互覆盖较新的状态。

#### Scenario: Stale mutation is rejected
- **WHEN** 状态变更请求携带的资源锁版本已不是当前版本
- **THEN** 系统返回稳定冲突错误且不改变资源状态、不触发 Runtime 同步

#### Scenario: Repeated approval has one effect
- **WHEN** 同一审核请求因超时或重试被提交多次
- **THEN** 系统最多产生一次审核状态转移和一次对应的全局 revision 变化，重复请求返回同一最终结果或稳定冲突

### Requirement: MCP management is tenant scoped and authorized
系统 SHALL 在每个 MCP 读写操作中强制使用当前平台范围和管理权限；不同平台的同 ID 资源不得被读取、修改、删除或作为 Runtime 配置返回。

#### Scenario: Foreign platform access is denied
- **WHEN** 管理员使用另一个平台的 MCP ID 请求列表外的详情或状态变更
- **THEN** 系统返回未找到或稳定无权限错误，不改变任何 MCP 和 Runtime 状态

### Requirement: MCP lists are paginated and redact sensitive configuration
系统 SHALL 提供有界分页列表，并只返回名称、描述、传输类型、端点摘要、状态、版本、工具数量和时间等安全字段；列表和审计不得返回密码、Token、完整请求头、环境变量值或原始配置正文。

#### Scenario: List returns safe page data
- **WHEN** 管理员按状态、关键词和分页参数查询 MCP
- **THEN** 响应返回稳定分页结构，条目只包含安全摘要，页大小受到服务端上限约束

### Requirement: MCP operations are auditable with a stable error contract
系统 SHALL 对上传、审核、启停、删除和 Runtime 同步失败记录操作者、平台、目标 ID、版本、动作、结果和 traceId；公开错误必须包含稳定 `errorCode`、中文 `message` 和 `traceId`，不得暴露内部异常或凭据。

#### Scenario: Successful review is auditable
- **WHEN** 管理员成功审核 MCP 版本
- **THEN** 系统保存包含操作者、资源、版本、结果和 traceId 的操作审计记录

#### Scenario: Runtime sync failure is diagnosable but safe
- **WHEN** MCP 配置同步或连接失败
- **THEN** 系统记录受控诊断信息和失败状态，前端得到稳定错误信息，不包含上游响应正文、Token 或本地路径
