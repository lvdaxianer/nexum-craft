# organization/bootstrap-data Specification

## Purpose

定义私有化平台在组织数据为空或缺少内置记录时加载可编辑组织数据的启动行为。

## Requirements

### Requirement: Empty organization tables load editable built-in data

系统 SHALL 在当前平台的活跃部门、角色或用户数据为空时，从 classpath JSON 读取对应的内置数据并导入；启动时不得覆盖非空表中的既有数据。

#### Scenario: Fresh platform receives the root department

- **WHEN** 当前平台没有活跃部门且应用启动
- **THEN** 系统从 JSON 创建唯一的 `lvdaxianer` 根部门，不创建山东分公司或其他未配置部门

#### Scenario: Existing organization data is preserved

- **WHEN** 当前平台已经存在活跃部门、角色或用户且应用再次启动
- **THEN** 系统不删除、不覆盖对应表中的既有数据，重复启动也不产生重复记录

### Requirement: Built-in roles have explicit menu boundaries

系统 SHALL 初始化 `platform-admin` 和 `development` 两个角色；管理员角色拥有全部已注册菜单权限及用户管理权限，开发者角色仅拥有工作台、项目和会话三个叶子菜单权限。

#### Scenario: Administrator receives all registered permissions

- **WHEN** 空角色表在启动时加载内置角色
- **THEN** `platform-admin` 拥有当前菜单权限目录全部叶子权限和 `platform:user:manage`

#### Scenario: Developer cannot bypass menu permissions

- **WHEN** 空角色表在启动时加载 `development`
- **THEN** 开发者只获得三个配置的菜单权限，未配置菜单对应的接口仍由服务端拒绝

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
