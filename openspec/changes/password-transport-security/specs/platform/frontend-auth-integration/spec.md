# Spec Delta

## MODIFIED Requirements

### Requirement: Browser authentication is verifiable against Spring Boot

真实浏览器流程 MUST 能够获取验证码和密码加密公钥、在提交登录前使用 Web Crypto 完成密码加密、完成登录、使用 Refresh Cookie 恢复会话，并在退出前要求用户确认。受保护的普通 API 和 Nexum bridge 请求在短期 Access Token 过期但 Refresh Cookie 有效时 MUST 自动刷新并继续原操作；Refresh Cookie 失效时 MUST 清理本地登录态并提供重新登录路径。

#### Scenario: User logs in through the real API without plaintext password transmission

- **WHEN** 用户输入管理员凭据和验证码并提交登录
- **THEN** 浏览器先获取当前公钥，再提交只含密码加密对象的请求；后续受保护请求携带内存中的 Access Token

#### Scenario: User logs in through the real API

- **WHEN** user enters the configured admin credentials and the displayed captcha code
- **THEN** the browser reaches the dashboard and subsequent protected requests carry the in-memory Access Token

#### Scenario: Idle browser request refreshes its access credential

- **WHEN** an authenticated browser remains idle beyond the Access Token lifetime and then sends a protected API or Nexum bridge request
- **THEN** the browser uses the HttpOnly Refresh Cookie to obtain a rotated Access Token, retries the original request once, and preserves the current page and Nexum Session

#### Scenario: Refresh expiry provides a login recovery path

- **WHEN** an idle protected request cannot refresh because the Refresh Cookie is expired, revoked, or unavailable
- **THEN** the browser clears the in-memory authenticated user, keeps the failed operation recoverable, and directs the user to log in again

#### Scenario: User logs out through the real API

- **WHEN** authenticated user clicks the logout action and confirms the logout dialog
- **THEN** the browser calls the logout API, returns to the login page, clears the local session, and a later protected request cannot use the revoked session

#### Scenario: User cancels logout

- **WHEN** authenticated user opens the logout dialog and cancels, closes it, or presses Escape
- **THEN** the browser remains on the current page, keeps the current session, and does not call the logout API

#### Scenario: Development login uses the shared admin credential

- **WHEN** the real browser authentication test runs against the development backend
- **THEN** it submits the same administrator password as the development login form default, namely `Thing@123456`

#### Scenario: Password-key request fails recoverably

- **WHEN** 公钥获取或密码加密失败
- **THEN** 登录表单停止提交状态、保留用户输入并显示可重试的安全错误，不发送原始密码请求
