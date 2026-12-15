# Tasks

## 1. 会话资源与临时工作区基础

- [x] 1.1 **会话领域与数据库迁移**：新增 `conversation_sessions`、`conversation_session_workspaces`、`conversation_tags`、`conversation_session_tags`；补齐 UUID、归属、状态、标题来源、Fork 来源、版本和分页索引；保持现有项目工作区表不变；覆盖 H2/PostgreSQL 迁移测试和实体约束测试。
- [x] 1.2 **会话元数据服务与 API**：实现快速会话创建、分页列表、详情、标题更新、标签 CRUD/绑定、归档/恢复；使用当前认证用户做所有权校验，实现创建幂等和失败补偿；完成 Controller/API 契约测试和 `apis/session-management.md`。

## 2. Runtime 会话与 Fork 边界

- [x] 2.1 **独立会话 Runtime Gateway**：扩展会话创建请求支持无项目临时工作区、默认模型和会话提示词；接入 Runtime Fork，复制消息历史并转译稳定错误；增加请求耗时 DEBUG、失败 WARN 和超时边界测试。
- [x] 2.2 **会话同源代理**：新增会话范围的 Chat Protocol/SSE 代理，校验会话归属、状态和 Runtime Session ID；归档时拒绝所有资源写操作，保留历史读取和 Last-Event-ID checkpoint。

## 3. 会话模式前端

- [x] 3.1 **导航、路由、API/store**：新增独立“会话”菜单、`/sessions` 和归档管理路由；实现显式分页、关键字/标签 query、稳定 ID 增量合并和请求序列保护。
- [ ] 3.2 **三列会话页面**：实现标签列、会话列表列、聊天列；创建立即进入“新会话”，首条消息后自动标题；实现标签管理、改名、Fork、归档/恢复及 loading/error/empty/retry 状态。
- [ ] 3.3 **交互测试与响应式验证**：覆盖重复点击、慢网络、失败重试、键盘 Escape、URL 恢复、窄屏切换、归档只读和 Fork 成功/失败路径。

## 4. 集成验证与收尾

- [ ] 4.1 **规范与回归**：运行 `openspec validate quick-session-mode --strict`、后端全量测试、前端 typecheck/unit/build，完成 plan-implementation consistency audit、code-review-spec、frontend-interaction-guidelines 和 backend-reliability-guidelines 审查。
- [ ] 4.2 **按任务审计、提交、合并与归档**：每个任务在独立分支完成 RED/GREEN、审查和 per-task audit 后使用中文 Conventional Commit 提交；合并回 `develop`，完成最终审计并归档 OpenSpec change。
