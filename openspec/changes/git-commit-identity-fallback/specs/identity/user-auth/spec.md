# Spec Delta

## MODIFIED Requirements

### Requirement: Authenticated requests carry a revocable session

系统 SHALL 使用短期 Bearer Access Token 建立当前用户上下文，并使用长期 Refresh Token 刷新访问凭证；系统必须支持退出撤销整条会话，失效凭证不得访问受保护资源。当前用户摘要 SHALL 包含用户管理邮箱，供 Git 提交身份回退使用，但不得包含密码、令牌或密钥。

#### Scenario: Authenticated user reads current identity
- **WHEN** 请求携带有效 Access Token 调用当前用户接口
- **THEN** 系统返回用户、部门、角色和用户管理邮箱摘要

#### Scenario: User refreshes an expired access credential
- **WHEN** 客户端携带有效 Refresh Token 调用刷新接口
- **THEN** 系统返回新的 Access Token，并轮换 Refresh Token，旧 Refresh Token 不能再次使用

#### Scenario: User logs out
- **WHEN** 用户携带有效 Access Token 调用退出接口
- **THEN** 系统撤销当前会话、清理刷新凭证并返回成功结果，原有双 Token 均不能继续使用

#### Scenario: Missing or expired credential is rejected
- **WHEN** 请求未携带凭证，或凭证已过期、已撤销或已轮换
- **THEN** 系统返回稳定的未认证错误结构并拒绝业务处理
