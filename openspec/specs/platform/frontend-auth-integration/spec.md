# Frontend Authentication Integration

## Purpose

为私有化平台提供可重复的前端真实认证联调入口，让开发环境能够连接 Spring Boot，并以浏览器可观察行为验证登录、刷新恢复和退出登录。

## Requirements

### Requirement: Development requests reach the configured backend

开发模式下，前端 MUST 使用真实 HTTP API，并将 `/api` 请求转发到配置的 Spring Boot 地址；测试模式 MUST 保持可重复的 Mock transport。

#### Scenario: Development server proxies the API

- **WHEN** developer starts the frontend in development mode and requests `/api/v1/auth/captcha`
- **THEN** the request reaches the configured Spring Boot origin with the `/api/v1` path preserved

#### Scenario: Test mode remains isolated

- **WHEN** frontend unit tests run without a live backend
- **THEN** authentication requests use Mock transport and the suite does not require a network service

#### Scenario: Development mode restores a session after reload

- **WHEN** the frontend runs in development mode without an explicit transport override and the user reloads after login
- **THEN** the application uses HTTP transport consistently and restores the session through the HttpOnly Refresh Cookie

### Requirement: Browser authentication is verifiable against Spring Boot

真实浏览器流程 MUST 能够获取验证码、完成登录、使用 Refresh Cookie 恢复会话，并在退出前要求用户确认，退出后清理本地状态；开发联调入口使用与后端开发配置一致的管理员凭据。受保护的普通 API 和 Nexum bridge 请求在短期 Access Token 过期但 Refresh Cookie 有效时 MUST 自动刷新并继续原操作；Refresh Cookie 失效时 MUST 清理本地登录态并提供重新登录路径。

#### Scenario: User logs in through the real API

- **WHEN** user enters the configured admin credentials and the displayed captcha code
- **THEN** the browser reaches the dashboard and subsequent protected requests carry the in-memory Access Token

#### Scenario: Idle browser request refreshes its access credential

- **WHEN** an authenticated browser remains idle beyond the Access Token lifetime and then sends a protected API or Nexum bridge request
- **THEN** the browser uses the HttpOnly Refresh Cookie to obtain a rotated Access Token, retries the original request once, and preserves the current page and Nexum Session

#### Scenario: Refresh expiry provides a login recovery path

- **WHEN** an idle protected request cannot refresh because the Refresh Cookie is expired, revoked, or unavailable
- **THEN** the browser clears the in-memory authenticated user, stops presenting the stale authenticated page, and directs the user to the login page so the failed operation can be retried after authentication

#### Scenario: A protected retry that remains unauthorized provides a login recovery path

- **WHEN** a protected request is retried after refresh and the retry still returns HTTP 401
- **THEN** the browser clears the in-memory authenticated user and directs the user to the login page without attempting an additional refresh loop

#### Scenario: Authentication bootstrap requests do not trigger a login loop

- **WHEN** the browser calls a login, captcha, or refresh endpoint that is explicitly unauthenticated
- **THEN** a 401 response is returned to that operation without invoking the protected-session loss redirect

#### Scenario: User logs out through the real API

- **WHEN** authenticated user clicks the logout action and confirms the logout dialog
- **THEN** the browser calls the logout API, returns to the login page, clears the local session, and a later protected request cannot use the revoked session

#### Scenario: User cancels logout

- **WHEN** authenticated user opens the logout dialog and cancels, closes it, or presses Escape
- **THEN** the browser remains on the current page, keeps the current session, and does not call the logout API

#### Scenario: Development login uses the shared admin credential

- **WHEN** the real browser authentication test runs against the development backend
- **THEN** it submits the same administrator password as the development login form default, namely `Thing@123456`
