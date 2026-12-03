# 记住我登录策略设计

## 目标

登录页提供“记住我（7天内免登录）”，减少可信设备上的重复输入，同时不保存密码，也不改变双 Token 的安全边界。

## 方案

- `rememberMe=false`：Refresh Cookie 为浏览器会话 Cookie，不设置 `Max-Age`；服务端刷新会话默认有效 12 小时。
- `rememberMe=true`：Refresh Cookie 与服务端刷新会话默认有效 7 天。
- Access Token 始终只保存在前端内存中，Refresh Token 始终只通过 HttpOnly Cookie 传输。
- `UserSession.rememberMe` 持久化登录选择，Refresh Token 轮换时沿用原策略。
- 退出登录撤销服务端会话并清理 Cookie；浏览器启动时继续通过 `/auth/refresh` 静默恢复。

## 影响范围

- 后端登录请求、会话实体、刷新结果、Cookie 输出和 Flyway 迁移。
- 前端登录表单与认证请求类型。
- 认证 REST API 与前端传输文档。

## 验证标准

1. 未勾选时 `Set-Cookie` 不包含 `Max-Age`。
2. 勾选时 `Set-Cookie` 包含默认七天的 `Max-Age=604800`。
3. Refresh Token 轮换后仍保持登录时的策略。
4. 现有验证码、双 Token 轮换、重放撤销和退出登录测试继续通过。
