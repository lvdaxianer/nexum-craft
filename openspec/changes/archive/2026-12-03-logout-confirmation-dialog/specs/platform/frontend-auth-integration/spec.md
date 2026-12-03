# Spec Delta

## MODIFIED Requirements

### Requirement: Browser authentication is verifiable against Spring Boot

真实浏览器流程 MUST 能够获取验证码、完成登录、使用 Refresh Cookie 恢复会话，并在退出前要求用户确认，退出后清理本地状态。

#### Scenario: User logs in through the real API

- **WHEN** user enters the configured admin credentials and the displayed captcha code
- **THEN** the browser reaches the dashboard and subsequent protected requests carry the in-memory Access Token

#### Scenario: User logs out through the real API

- **WHEN** authenticated user clicks the logout action and confirms the logout dialog
- **THEN** the browser calls the logout API, returns to the login page, clears the local session, and a later protected request cannot use the revoked session

#### Scenario: User cancels logout

- **WHEN** authenticated user opens the logout dialog and cancels, closes it, or presses Escape
- **THEN** the browser remains on the current page, keeps the current session, and does not call the logout API
