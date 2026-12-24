# Spec Delta

## MODIFIED Requirements

### Requirement: Built-in users are directly loginable and belong to the root department

系统 SHALL 使用认证配置提供的用户名和密码初始化管理员与开发者用户，将两者放入 `lvdaxianer` 部门并绑定对应角色；密码 SHALL 只保存为密码摘要，不得写入组织 JSON。生产环境 SHALL 要求管理员用户名和密码完整配置后才允许启动；未配置时必须明确失败，不得静默跳过管理员创建。

#### Scenario: Fresh platform can sign in with both built-in accounts

- **WHEN** 空用户表启动且 `admin`、`developer` 凭据配置完整
- **THEN** 系统创建两个启用用户，管理员绑定 `platform-admin`，开发者绑定 `development`，两者部门均为 `lvdaxianer`

#### Scenario: Missing developer credentials do not create a plaintext fallback account

- **WHEN** 开发者凭据未配置
- **THEN** 系统不创建开发者用户，且不把密码明文写入数据库、日志或 JSON

#### Scenario: Production missing admin credentials fails fast

- **WHEN** 生产环境缺少管理员用户名或密码并执行启动初始化
- **THEN** 应用启动失败并指出 `NEXUM_AUTH_ADMIN_USERNAME` 或 `NEXUM_AUTH_ADMIN_PASSWORD` 需要配置，且不创建不完整的管理员账号

#### Scenario: Production provisions an admin with the configured secret

- **WHEN** 生产环境提供管理员密码，未覆盖用户名且用户表为空
- **THEN** 系统使用 `admin` 用户名创建启用管理员，绑定 `platform-admin` 角色及全部管理员权限，密码仅以摘要保存

#### Scenario: Repeated production startup is idempotent

- **WHEN** 生产环境使用相同管理员配置重复启动
- **THEN** 系统保留同一个管理员及其角色关系，不创建重复用户或重复关系
