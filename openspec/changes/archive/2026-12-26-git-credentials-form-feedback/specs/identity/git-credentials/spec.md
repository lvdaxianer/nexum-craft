# Spec Delta

## MODIFIED Requirements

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

- **WHEN** 用户提交 SSH 地址前缀、SSH 账号、私钥和可选 Passphrase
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
