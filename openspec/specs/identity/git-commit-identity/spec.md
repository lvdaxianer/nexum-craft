# identity/git-commit-identity Specification

## Purpose

为共享服务器上的平台用户提供可追溯且不会互相覆盖的 Git 提交人身份，支持用户级覆盖值并在缺少覆盖值时回退到用户管理资料。

## Requirements

### Requirement: Git commit identity resolves by explicit fallback order

系统 SHALL 为当前用户解析 Git `user.name` 和 `user.email`；Git 覆盖值可选，缺失时分别回退到用户管理中的展示名和邮箱。

#### Scenario: Both Git overrides are configured

- **WHEN** 当前用户配置了非空 Git name 和 Git email
- **THEN** 提交身份使用这两个 Git 覆盖值

#### Scenario: Git overrides are absent

- **WHEN** 当前用户未配置 Git name 或 Git email
- **THEN** 对应字段分别使用用户管理中的展示名或邮箱

#### Scenario: Required fallback data is absent

- **WHEN** Git 覆盖值和对应的用户管理回退值都为空
- **THEN** 系统阻止提交并返回 `GIT_COMMIT_IDENTITY_REQUIRED`，不使用服务器全局 Git 身份

### Requirement: Git commits use the resolved identity without global mutation

系统 SHALL 在平台可控的 Git 提交路径中使用解析出的 `user.name` 和 `user.email`，且不得修改服务器级或其他用户共享的全局 Git 配置。

#### Scenario: Commit is executed on a shared server

- **WHEN** 当前用户在工作区提交代码
- **THEN** Git 提交记录使用当前用户解析出的 name 和 email，且其他用户的提交身份不被改变

#### Scenario: Git identity cannot be resolved

- **WHEN** 提交前无法解析完整的 name/email
- **THEN** 系统不执行提交，并返回可恢复的配置错误

### Requirement: Git identity overrides are isolated to the current user

系统 SHALL 仅允许已认证用户读取和修改自己的 Git 提交身份覆盖值；普通响应不得暴露其他用户的配置。

#### Scenario: User updates own identity

- **WHEN** 已认证用户提交自己的 Git name 或 Git email
- **THEN** 系统保存并返回当前用户的配置摘要及回退后的最终身份

#### Scenario: Unauthenticated identity mutation is rejected

- **WHEN** 未认证请求读取或修改 Git 提交身份配置
- **THEN** 系统返回稳定的未认证错误且不修改任何用户数据
