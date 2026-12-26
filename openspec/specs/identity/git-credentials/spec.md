# identity/git-credentials Specification

## Purpose
为每个登录用户提供隔离的 Git 账号凭据管理能力，使平台能够按仓库地址自动选择 SSH 或 HTTPS 认证信息，同时避免敏感凭据暴露给浏览器、项目数据和运行日志。

## Requirements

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

### Requirement: Credentials support SSH and HTTPS authentication

系统 SHALL 支持 SSH 私钥认证和 HTTPS 用户名/Token 认证；不同认证类型 SHALL 只接受其对应的必填字段并进行服务端格式校验，前端 SHALL 在保存前提供字段级校验反馈和持续可见的地址格式示例。

#### Scenario: Create an HTTPS token credential
- **WHEN** 用户提交 HTTPS 地址前缀、用户名和 Token
- **THEN** 系统保存可用于该地址范围的 HTTPS 凭据，Token 不出现在响应中

#### Scenario: Create an HTTPS host credential without a trailing slash
- **WHEN** 用户提交 `https://git.example.com` 作为 HTTPS 地址前缀
- **THEN** 系统按 `https://git.example.com/` 规范化并保存凭据

#### Scenario: Explain an invalid address prefix
- **WHEN** Git 地址前缀不符合支持的 HTTPS、`ssh://` 或 SCP 格式
- **THEN** 前端在地址字段附近指出地址格式错误，并展示可直接参考的正确示例，而不是只显示笼统的“参数无效”

#### Scenario: Create an SSH private-key credential
- **WHEN** 用户提交 SSH 地址前缀、账号和包含 `PRIVATE KEY-----` 的私钥
- **THEN** 系统保存 SSH 凭据，私钥不出现在响应中

#### Scenario: Reject an incomplete credential
- **WHEN** 用户提交缺少私钥、Token、账号或地址前缀的凭据
- **THEN** 前端阻止保存并显示对应字段错误，服务端返回稳定字段级校验错误且不创建部分记录

### Requirement: Users configure optional Git commit identity overrides

系统 SHALL 允许已登录用户读取和修改自己的 Git 提交人 name/email 可选覆盖值，不要求平台菜单权限；空覆盖值分别回退到用户管理展示名和邮箱，接口不得返回 Token、私钥或 Passphrase；name 和 email 字段 SHALL 能稳定接收、保留和提交用户输入。

#### Scenario: Explain fallback when overrides are absent
- **WHEN** 用户未设置 Git name 或 Git email 覆盖值
- **THEN** Git identity 页面明确说明对应字段使用用户管理资料

#### Scenario: Edit Git commit identity fields
- **WHEN** 用户在 Git name 或 Git email 字段输入覆盖值
- **THEN** 输入值持续显示在字段中，并在保存时提交最新输入值

### Requirement: Git address prefixes resolve deterministically

系统 SHALL 将 HTTPS、`ssh://` 和 SCP 风格 Git 地址规范化，并按当前用户的匹配范围选择凭据；HTTPS 主机级地址 SHALL 规范化为以 `/` 结尾的根路径；更长的主机路径前缀优先，同级多个启用凭据 SHALL 视为冲突而拒绝自动选择。

#### Scenario: Normalize an HTTPS host prefix
- **WHEN** Git 凭据地址为 `https://git.example.com`
- **THEN** 规范化结果为 `https://git.example.com/`，并可匹配该主机下的仓库地址

#### Scenario: Resolve the longest matching prefix
- **WHEN** 用户同时配置 `git.example.com/` 和 `git.example.com/team-a/`，项目来源为 `git.example.com/team-a/app.git`
- **THEN** 系统选择 `team-a` 的凭据

#### Scenario: Reject an ambiguous prefix
- **WHEN** 同一用户为同一认证类型配置两个相同优先级且都匹配项目来源的启用凭据
- **THEN** 系统返回稳定的凭据冲突错误，不随机选择任何凭据
