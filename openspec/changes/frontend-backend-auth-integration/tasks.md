# Tasks

## 1. 联调配置

- [x] 1.1 配置 Vite 开发代理、开发/测试 transport 选择和环境变量模板；通过前端类型检查与 Mock 单测验证。
- [x] 1.2 更新前端联调文档，记录启动顺序、健康检查、管理员凭据注入和安全边界；通过文档命令核验。
- [x] 1.3 统一 API 运行模式判断，确保开发模式默认 HTTP 时刷新页面仍能通过 Refresh Cookie 恢复会话；通过真实浏览器刷新场景验证。

## 2. 真实认证验证

- [x] 2.1 使用 Spring Boot test profile 启动真实后端并验证验证码、登录、`/me`、Refresh 和退出接口；通过 HTTP 请求检查 Cookie 与失效行为。
- [x] 2.2 使用浏览器连接真实前后端，验证登录进入工作台、退出回到登录页和退出后受保护请求失效；记录完整测试结果。

## Workflow follow-up

- 完成代码审查、前端交互审查、可靠性审查和 per-task audit 后合并回 `develop`。
- 全部任务完成后归档 `frontend-backend-auth-integration` 并核对集成分支状态。
