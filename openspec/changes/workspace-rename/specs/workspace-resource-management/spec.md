# Spec Delta

## ADDED Requirements

### Requirement: Workspace names can be renamed through a scoped update

系统 SHALL 提供独立的工作区名称修改能力，并在服务端校验工作区访问边界、名称非空、长度限制和同一项目内唯一性。

#### Scenario: Rename an accessible workspace

- **WHEN** 已认证用户使用合法且未占用的名称修改可访问工作区
- **THEN** 系统只更新该工作区名称并返回最新工作区资源

#### Scenario: Reject an invalid or duplicate workspace name

- **WHEN** 用户提交空名称、超长名称或项目内已存在的名称
- **THEN** 系统返回稳定的参数错误或冲突错误，且工作区名称保持不变

#### Scenario: Reject renaming an inaccessible workspace

- **WHEN** 用户尝试修改不属于当前平台或无权访问的工作区
- **THEN** 系统拒绝请求且不泄露工作区详情

### Requirement: Workspace rename is reflected across workspace surfaces

系统 SHALL 在重命名成功后将最新名称同步到工作区列表、工作区标签和当前会话的标题展示。

#### Scenario: Update all visible workspace labels after rename

- **WHEN** 重命名接口成功返回新的工作区名称
- **THEN** 所有引用该工作区 ID 的已加载展示区域更新名称，其他工作区和用户输入保持不变

#### Scenario: Preserve input after a failed rename

- **WHEN** 重命名请求失败
- **THEN** 重命名界面停止加载、保留用户输入并显示可理解的错误和重试入口
