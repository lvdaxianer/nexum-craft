# platform/prompt-version-history Specification

## Purpose

定义 Prompt 不可变版本历史的分页查询和只读详情能力，保证平台隔离、逻辑删除保护和版本正文可追溯。

## Requirements

### Requirement: Prompt version history is paginated and isolated

系统 SHALL 按指定 Prompt 返回版本号倒序的分页版本摘要，并仅返回当前平台且未逻辑删除资源的版本。

#### Scenario: List prompt versions

- **WHEN** 已登录用户以合法 `page` 和 `pageSize` 查询一个存在的 Prompt 版本历史
- **THEN** 系统返回分页元数据、版本号倒序的版本摘要、创建时间和当前版本标识

#### Scenario: Reject invalid pagination

- **WHEN** 调用方传入小于 1 的 `page` 或 `pageSize` 超出接口上限
- **THEN** 系统返回参数校验错误且不执行版本查询

#### Scenario: Hide deleted or cross-platform prompt history

- **WHEN** 调用方查询已逻辑删除的 Prompt，或使用其他平台的 Prompt ID
- **THEN** 系统返回 Prompt 不存在错误，不泄露版本是否存在

### Requirement: Prompt version detail is read-only

系统 SHALL 根据 Prompt ID 和版本号返回指定不可变版本的正文与审计信息，查询不得修改资源、版本或当前状态。

#### Scenario: Read a version detail

- **WHEN** 调用方查询存在的 Prompt 版本号
- **THEN** 系统返回版本号、正文、创建时间和当前版本标识

#### Scenario: Read a missing version

- **WHEN** 调用方查询不存在的版本号
- **THEN** 系统返回 Prompt 版本不存在错误且不改变任何数据
