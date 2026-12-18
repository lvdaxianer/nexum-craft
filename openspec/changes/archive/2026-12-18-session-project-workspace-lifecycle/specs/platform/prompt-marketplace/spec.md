# Spec Delta

## MODIFIED Requirements

### Requirement: Prompt options expose only usable public resources

系统 SHALL 只向已认证用户的项目创建选项返回当前平台内 `APPROVED + PUBLIC + enabled + deleted=false` 的 Prompt，并包含当前版本正文；该读取能力 SHALL 不要求 Prompt 管理权限，创建/编辑/审核/发布等写操作仍按现有权限规则执行。

#### Scenario: List usable prompt options as an ordinary user

- **WHEN** 普通用户读取 Prompt 选项
- **THEN** 已发布且可用资源正常返回，待审核、下架、停用或删除资源不出现在选项中，接口不返回无权限错误

#### Scenario: List usable prompt options

- **WHEN** 用户读取 Prompt 选项
- **THEN** 已发布资源包含正文，待审核、下架、停用或删除资源不出现在选项中

#### Scenario: List usable prompt options as an administrator

- **WHEN** 管理员读取 Prompt 选项
- **THEN** 响应仍只返回项目创建可用的已发布资源，不因管理员身份扩大选项范围

#### Scenario: Unauthorized prompt management remains denied

- **WHEN** 普通用户调用 Prompt 编辑、审核或发布接口
- **THEN** 服务端返回 `403` 且不改变 Prompt 状态
