# Tasks

## Task T1：实现 Git 提交人配置、回退与凭据校验

- [x] T1.1 增加用户邮箱、Git name/email 可选覆盖字段及兼容数据库迁移；扩展用户管理、当前用户身份和 Git identity API，保持当前用户/平台边界与稳定错误契约。
- [x] T1.2 在 Git 凭据页面补齐 Token/SSH 私钥字段级必填校验，并增加 Git name/email 可选配置与未设置时使用用户管理值的说明；补齐用户管理邮箱输入、回填、保存和失败恢复。
- [x] T1.3 在平台可控 Git commit 执行路径注入解析后的 `user.name`/`user.email`，在工作区系统提示词中声明强制提交身份；缺少最终身份时阻止提交，不修改服务器全局 Git 配置。
- [x] T1.4 补充前端、后端、迁移、终端命令和会话提示词测试，更新 `apis/git-credentials.md` 及受影响模块文档。
- [x] T1.5 运行 OpenSpec 严格校验、前端聚焦/全量测试、后端聚焦/全量测试、构建和最终差异审计，修复全部发现的问题。

### Task boundary and dispatch plan

- **模块代理名**：Git commit identity integration
- **责任范围**：当前用户 Git identity、用户邮箱回退、凭据表单校验、Coding terminal commit 注入、workspace session prompt、相关测试与 API 文档。
- **允许修改**：`backend/src/main/**`、`backend/src/test/**`、`frontend/src/**`、`frontend/tests/**`、`apis/**`、`openspec/changes/git-commit-identity-fallback/**`。
- **范围外**：Git clone 地址匹配规则、Token/私钥加密算法、服务器全局 Git 配置、无关现有工作区改动。
- **依赖**：当前认证用户和用户管理实体、Git 凭据服务、Coding workspace terminal、workspace prompt renderer、Flyway 迁移目录。
- **聚焦验证**：`cd frontend && npm run test:unit -- src/modules/account/git-credentials/pages/GitCredentialsPage.spec.ts src/modules/account/git-credentials/components/GitCredentialForm.spec.ts`；`cd backend && mvn -q -Dtest='*Git*Test,*User*Test,*WorkspaceControllerTest' test`。
- ** broader verification**：`cd frontend && npm run typecheck && npm run test:unit && npm run build`；`cd backend && mvn -q test`；`openspec validate git-commit-identity-fallback --strict`。
- **交接证据**：变更文件清单、聚焦和全量命令输出、迁移兼容性说明、API 文档覆盖表、Git diff 审计结果。
- **代理调度**：不派发实现子代理。前后端共享用户实体、认证摘要、API 契约和提示词上下文，且任务 worktree 已恢复既有未提交改动；拆分代理会增加冲突和身份回退不一致风险，因此由主代理直接执行并记录此 fallback。
