# Spec Delta

## ADDED Requirements

### Requirement: Nexum permission interactions preserve platform authentication

系统 SHALL 让工作区 Session 和 Delivery Session 的 Nexum Chat Protocol 请求，包括权限策略读取与修改，复用当前平台 Access Token；浏览器不得在未携带平台身份时直接访问受保护的 Runtime bridge。

#### Scenario: Load permission mode for an authenticated session

- **WHEN** 已登录用户打开云端会话的权限设置
- **THEN** 权限策略请求通过当前平台 bridge 发出并携带 `Authorization: Bearer <ACCESS_TOKEN>`，成功读取当前权限模式，不显示“未认证”

#### Scenario: Apply permission mode for an authenticated session

- **WHEN** 已登录用户切换“每次询问”“智能审批”或“完全访问”
- **THEN** 查询、删除和创建权限策略的请求均携带当前平台 Access Token，并在成功后更新界面模式

#### Scenario: Chat surface waits for the authenticated adapter

- **WHEN** 工作区会话仍在恢复 Session binding 或创建带认证的 adapter
- **THEN** Chat Surface 不发起默认 `127.0.0.1:4097` Runtime 请求；adapter 准备完成后才加载历史、状态、模型和权限策略
