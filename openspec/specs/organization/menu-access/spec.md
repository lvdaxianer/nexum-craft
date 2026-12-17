# organization/menu-access Specification

## Purpose

为平台提供以叶子菜单为粒度的访问边界，使菜单可见性、路由访问和接口授权遵循同一套角色权限事实，并在缺少配置时安全拒绝。

## Requirements

### Requirement: Leaf menu permissions control navigation

系统 SHALL 为每个可访问的叶子菜单提供稳定权限编码，并仅向拥有该编码的用户展示对应导航项和允许访问对应路由。

#### Scenario: User sees only assigned leaf menus
- **WHEN** 用户拥有角色管理菜单权限但没有人员管理菜单权限
- **THEN** 侧边栏显示角色管理且隐藏人员管理，用户可以访问角色管理路由

#### Scenario: Direct route access is denied
- **WHEN** 用户没有某叶子菜单权限并直接打开该菜单的路由地址
- **THEN** 系统阻止该路由并展示无权限状态，不执行该页面的业务加载

### Requirement: Parent menus are derived from children

系统 SHALL 不为父菜单保存独立授权记录，并根据可见子菜单实时计算父菜单的隐藏、半选和完整状态。

#### Scenario: Parent is hidden without children
- **WHEN** 用户没有某父菜单下的任何子菜单权限
- **THEN** 系统隐藏该父菜单及其子菜单入口

#### Scenario: Parent is partially visible
- **WHEN** 用户只拥有某父菜单下部分子菜单权限
- **THEN** 系统显示父菜单为部分可用状态，且仅展示已授权子菜单

### Requirement: APIs require the owning leaf menu

系统 SHALL 为受保护接口固定声明所属叶子菜单权限；请求缺少该菜单权限时 MUST 在执行接口前返回 `403`。对于不返回敏感配置、仅提供已认证平台健康状态的显式登记接口，系统 MAY 声明“仅需已认证”的策略，不得借此放宽平台设置、数据读取或写入接口。

#### Scenario: Menu permission is missing
- **WHEN** 已认证用户直接调用一个未配置所属菜单权限的受保护接口
- **THEN** 系统返回 `403` 且不执行接口业务逻辑

#### Scenario: Menu permission and operation permission are both checked
- **WHEN** 用户拥有页面菜单权限但没有目标操作权限
- **THEN** 系统拒绝创建、编辑或删除等操作并返回 `403`

#### Scenario: Authenticated user reads non-sensitive platform health status
- **WHEN** 已认证用户调用显式登记的根目录健康状态接口
- **THEN** 系统允许读取健康状态，但响应不包含平台设置路径或其它敏感配置

#### Scenario: Platform settings remain administrator-only
- **WHEN** 普通已认证用户调用平台设置查询或修改接口
- **THEN** 系统返回 `403`，平台设置数据不被读取或修改

### Requirement: Unmapped protected APIs fail closed

系统 SHALL 对受保护 API 的菜单策略采用默认拒绝，任何未声明有效菜单策略的受保护接口不得因漏配而放行。

#### Scenario: Protected endpoint has no policy
- **WHEN** 受保护接口没有可解析的菜单策略或显式登记的仅认证健康状态策略
- **THEN** 系统返回 `403` 或等价的安全拒绝结果，并记录可审计的策略缺失信息

### Requirement: Built-in super administrator has full registered access

系统 SHALL 预置一个绑定稳定角色编码 `platform-admin` 的超级管理员用户，拥有全部已登记菜单和 API 策略访问权限；该内置角色不可被普通角色配置流程修改或清空。

#### Scenario: Super administrator accesses every registered menu API
- **WHEN** 绑定 `platform-admin` 的用户调用任一已登记菜单策略接口
- **THEN** 系统允许访问，即使该角色没有逐条保存的权限关系

#### Scenario: Super administrator cannot bypass an unknown protected API
- **WHEN** 绑定 `platform-admin` 的用户调用未登记策略的受保护 API
- **THEN** 系统仍返回 `403`，不执行接口业务逻辑

#### Scenario: Built-in super administrator role is immutable
- **WHEN** 管理员尝试修改或清空 `platform-admin` 角色及其权限
- **THEN** 系统返回 `409 ORGANIZATION_BUILT_IN_IMMUTABLE` 且授权数据不变
