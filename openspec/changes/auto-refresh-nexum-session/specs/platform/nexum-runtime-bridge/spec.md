# Spec Delta

## MODIFIED Requirements

### Requirement: Nexum permission interactions preserve platform authentication

系统 SHALL 让工作区 Session 和 Delivery Session 的 Nexum Chat Protocol 请求，包括 prompt、历史、状态、模型、事件订阅和权限策略读取与修改，复用当前平台 Access Token；当 Access Token 过期且 Refresh Cookie 仍有效时，客户端 SHALL 自动刷新凭证并仅重试原请求一次；浏览器不得在未携带平台身份时直接访问受保护的 Runtime bridge。

#### Scenario: Load permission mode for an authenticated session

- **WHEN** 已登录用户打开云端会话的权限设置
- **THEN** 权限策略请求通过当前平台 bridge 发出并携带 `Authorization: Bearer <ACCESS_TOKEN>`，成功读取当前权限模式，不显示“未认证”

#### Scenario: Apply permission mode for an authenticated session

- **WHEN** 已登录用户切换“每次询问”“智能审批”或“完全访问”
- **THEN** 查询、删除和创建权限策略的请求均携带当前平台 Access Token，并在成功后更新界面模式

#### Scenario: Expired access token is refreshed for Nexum requests

- **WHEN** Nexum 的 prompt、历史、状态、模型、事件订阅或权限策略请求因 Access Token 过期返回 401，且 Refresh Cookie 有效
- **THEN** 客户端通过现有 Refresh 接口轮换凭证，使用新的 Access Token 重试原请求一次，并继续当前 Nexum Session

#### Scenario: Refresh failure preserves a recoverable authentication error

- **WHEN** Nexum 请求返回 401 且 Refresh Cookie 已失效、被撤销或刷新失败
- **THEN** 客户端不无限重试、不创建新 Nexum Session，并将认证失败交给现有登录态清理和重新登录恢复路径

#### Scenario: Concurrent Nexum 401 responses share one refresh

- **WHEN** 多个 Nexum 请求同时因同一过期 Access Token 返回 401
- **THEN** 客户端只发起一次 Refresh 请求，所有请求等待同一刷新结果，并各自最多重试一次

#### Scenario: Chat surface waits for the authenticated adapter

- **WHEN** 工作区会话仍在恢复 Session binding 或创建带认证的 adapter
- **THEN** Chat Surface 不发起默认 `127.0.0.1:4097` Runtime 请求；adapter 准备完成后才加载历史、状态、模型和权限策略
