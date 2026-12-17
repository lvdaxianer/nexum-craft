# Spec Delta

## MODIFIED Requirements

### Requirement: APIs require the owning leaf menu

系统 SHALL 为受保护接口固定声明所属叶子菜单权限；请求缺少该菜单权限时 MUST 在执行接口前返回 `403`。对于不返回敏感配置、仅提供已认证平台健康状态的显式登记接口，系统 MAY 声明“仅需已认证”的策略，不得借此放宽平台设置、数据读取或写入接口。

#### Scenario: Menu permission is missing

- **WHEN** 已认证用户直接调用一个未配置所属菜单权限的普通受保护接口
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

#### Scenario: Unmapped protected APIs fail closed

- **WHEN** 受保护接口没有可解析的菜单或仅认证策略
- **THEN** 系统返回 `403` 或等价的安全拒绝结果，并记录可审计的策略缺失信息
