# Proposal

## Why

共享服务器上的多个用户可能共用同一份 Git 全局配置，导致提交记录显示为错误的提交人。当前 Git 凭据表单还没有把 Token/私钥的必填约束完整反馈给用户，也没有为提交身份提供可选覆盖与用户资料回退机制。

## What Changes

- 为 Git 凭据表单补齐地址、账号、Token/私钥的字段级必填和格式校验。
- 增加账号级可选 Git `user.name` 和 `user.email` 覆盖配置。
- 在用户管理中增加邮箱字段；未设置 Git 覆盖值时，使用用户展示名和用户管理邮箱。
- 在所有平台可控的 Git 提交路径中使用最终解析出的提交人身份，不修改服务器全局 Git 配置。
- 未能解析出有效 Git 提交身份时阻止提交并返回可恢复的配置提示。
- 更新数据库迁移、前后端测试、OpenSpec 规格和 REST API 文档。

## Capabilities

### New Capabilities

- `identity/git-commit-identity`: 管理账号级 Git 提交人覆盖值，并在提交时解析和强制使用最终身份。

### Modified Capabilities

- `identity/git-credentials`: 补充 Git 凭据敏感字段的前后端字段级校验行为。
- `identity/user-auth`: 当前用户摘要包含可用于 Git 提交回退的用户邮箱信息。
- `organization/user-lifecycle`: 用户管理支持维护用户邮箱，并对该字段进行服务端校验。
- `platform/workspace-session-prompt`: 工作区会话明确要求 Git 提交使用平台解析的提交人身份。

## Impact

- 前端 Git 凭据页面、用户管理表单、认证用户状态和国际化文案。
- 后端用户实体、认证摘要、用户管理接口、Git 提交身份接口、工作区终端/会话提示词和数据库迁移。
- `apis/git-credentials.md` 以及用户/认证相关模块 API 文档。
- 不新增第三方依赖；不修改服务器全局 Git 配置，不返回或记录 Git Token/私钥。
