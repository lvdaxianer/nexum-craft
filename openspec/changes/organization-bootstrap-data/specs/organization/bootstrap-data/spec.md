# organization/bootstrap-data Specification

## Purpose

定义私有化平台在组织数据为空时加载可编辑内置组织数据的启动行为。

## ADDED Requirements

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

系统 SHALL 使用认证配置提供的用户名和密码初始化管理员与开发者用户，将两者放入 `lvdaxianer` 部门并绑定对应角色；密码 SHALL 只保存为密码摘要，不得写入组织 JSON。

#### Scenario: Fresh platform can sign in with both built-in accounts

- **WHEN** 空用户表启动且 `admin`、`developer` 凭据配置完整
- **THEN** 系统创建两个启用用户，管理员绑定 `platform-admin`，开发者绑定 `development`，两者部门均为 `lvdaxianer`

#### Scenario: Missing developer credentials do not create a plaintext fallback account

- **WHEN** 开发者凭据未配置
- **THEN** 系统不创建开发者用户，且不把密码明文写入数据库、日志或 JSON
