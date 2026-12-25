# Spec Delta

## MODIFIED Requirements

### Requirement: Users manage only their own Git credentials

系统 SHALL 允许任何已登录用户创建、查看、修改、启用、停用、删除和复制归属于自己的 Git 凭据；这些个人账号能力 SHALL 不要求平台菜单权限或组织管理权限；每次操作 SHALL 同时校验平台和用户边界。

#### Scenario: Copy an own HTTPS token

- **WHEN** 已登录用户对自己已配置 HTTPS 凭据执行复制密钥动作
- **THEN** 系统返回该凭据的 Token，前端直接写入系统剪贴板，不在凭据列表或编辑表单中回显

#### Scenario: Copy an own SSH private key

- **WHEN** 已登录用户对自己已配置 SSH 凭据执行复制密钥动作
- **THEN** 系统返回该凭据的 SSH 私钥，前端直接写入系统剪贴板，不在凭据列表或编辑表单中回显

#### Scenario: Reject copying another user's credential

- **WHEN** 用户使用其他用户的凭据标识执行复制密钥动作
- **THEN** 系统返回稳定的未找到或无权限错误，且不返回任何密钥内容

#### Scenario: Copy action fails safely when no secret is configured

- **WHEN** 用户对没有已配置主密钥的凭据执行复制动作
- **THEN** 系统返回稳定业务错误，前端保留可操作状态且不写入空值或错误响应

#### Scenario: Create a personal SSH credential

- **WHEN** 用户提交 Git 地址前缀、SSH 账号、私钥和可选 Passphrase
- **THEN** 系统保存一条仅属于当前用户的启用凭据，并返回不含私钥或 Passphrase 的摘要

#### Scenario: Authenticated user without menu permission manages credentials

- **WHEN** 已登录用户没有任何平台菜单权限，但访问自己的 Git 凭据接口
- **THEN** 系统允许其查询和管理自己的凭据，不返回“无权限”错误

#### Scenario: Reject access to another user's credential

- **WHEN** 用户使用其他用户的凭据标识读取或变更凭据
- **THEN** 系统返回稳定的未找到或无权限错误，且不返回凭据内容

#### Scenario: Require authentication for personal credentials

- **WHEN** 未登录请求访问 Git 凭据接口
- **THEN** 系统拒绝请求并返回未认证错误

### Requirement: Credential secrets remain encrypted and undisclosed

系统 SHALL 对 SSH 私钥、Passphrase、HTTPS Token 等敏感字段加密保存；除当前用户对自己凭据执行明确的复制密钥动作外，API 响应、Git 地址、会话 Prompt、命令参数和日志 SHALL 不包含敏感明文。复制接口 SHALL 只返回被请求凭据的主密钥，不返回 Passphrase、其它凭据或列表数据。

#### Scenario: Ordinary credential responses remain redacted

- **WHEN** 用户查询、创建、修改、启用、停用或删除 Git 凭据
- **THEN** 响应只包含摘要或空结果，不包含 Token、SSH 私钥或 Passphrase 明文

#### Scenario: Copy secret is scoped and transient

- **WHEN** 当前用户成功调用自己的复制密钥接口
- **THEN** 服务端按平台和用户边界读取并解密目标主密钥，只在当前响应中返回一次；服务端不记录明文，前端不把明文放入列表、表单持久状态或本地存储

#### Scenario: List credentials after saving a secret

- **WHEN** 用户查询自己的 Git 凭据列表
- **THEN** 响应只包含认证类型、匹配范围、账号、状态和脱敏摘要，不包含任何可复用的密钥明文

#### Scenario: Credential encryption key is unavailable

- **WHEN** 服务端未配置凭据加密主密钥而用户尝试保存或使用敏感字段
- **THEN** 系统拒绝操作并返回安全的服务配置错误，不降级为明文存储
