# workspace-resource-management Specification Delta

## MODIFIED Requirements

### Requirement: Workspaces are persistent project resources

系统 SHALL 将工作区持久化并标记来源为 `PROJECT` 或 `SESSION`。项目工作区 SHALL 关联项目并继续支持现有项目查询、详情、创建、克隆和删除；会话工作区 SHALL 关联快速会话，且不得进入项目列表、项目统计或项目工作区查询。

#### Scenario: Create a session workspace

- **WHEN** 用户创建快速会话
- **THEN** 系统持久化一个 `SESSION` 来源工作区并返回会话可用的工作区边界，项目列表查询不返回该工作区

#### Scenario: Project queries exclude session workspaces

- **WHEN** 用户按项目查询工作区或读取项目统计
- **THEN** 结果只包含 `PROJECT` 来源工作区，已有项目工作区行为保持不变

#### Scenario: Create and reload a workspace

- **WHEN** 用户为一个可访问项目创建工作区
- **THEN** 系统持久化工作区并返回工作区 ID、项目 ID、状态和路径摘要；重新查询仍返回该工作区

#### Scenario: List workspaces by project

- **WHEN** 用户请求指定项目的工作区列表
- **THEN** 系统只返回该项目且属于当前平台的 `PROJECT` 来源工作区，并按稳定时间顺序返回

#### Scenario: Clone an accessible workspace

- **WHEN** 用户对可访问项目工作区发起克隆
- **THEN** 系统创建新的项目工作区资源并保留来源工作区关联，原工作区内容和状态不被修改

### Requirement: Workspace access is platform-scoped

系统 SHALL 对项目工作区按项目边界校验访问，对会话工作区按快速会话归属和状态校验访问；跨平台、跨用户或已归档会话的写入请求 SHALL 被拒绝。

#### Scenario: Session workspace access is scoped to its session

- **WHEN** 用户使用不属于自己的会话或已归档会话访问临时工作区
- **THEN** 系统返回安全的未找到、无权限或归档状态错误，不泄露目录和会话详情

#### Scenario: Cross-platform workspace access is rejected

- **WHEN** 用户通过工作区 ID 请求其它平台的资源
- **THEN** 系统返回安全的未找到或无权限错误，不泄露资源详情
