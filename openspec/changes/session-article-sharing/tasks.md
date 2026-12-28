# Tasks

## 1. 共享领域与后端持久化

- [x] 1.1 添加共享快照数据库迁移、领域实体、仓储和稳定错误码，覆盖 quick/workspace 两种 scope、token 摘要、过期/撤销状态、内容哈希和幂等约束；用后端持久化测试验证唯一约束、快照字段和重复请求安全。
- [x] 1.2 实现受控工作区 Markdown 快照服务，复用会话/工作区授权边界并拒绝绝对路径、路径穿越、符号链接越界、二进制和超限文件；用服务测试验证授权、路径安全、UTF-8/NUL 校验和后续磁盘修改不影响快照。
- [x] 1.3 实现受保护的共享创建、当前会话分页查询和撤销 API，以及无需登录的公开快照读取 API；用 Controller/Service 测试验证成功、未认证、越权、撤销、过期和稳定错误响应，并在 `apis/article-sharing.md` 完成所有受影响路由的完整契约文档。

## 2. Runtime 发布工具

- [x] 2.1 在 Runtime 注册 `publish_workspace_file_preview` tool resolver，使用服务间受控回调把当前 Runtime Session 和相对文件路径交给平台共享服务；补充运行时配置、环境样例和 `project-hygiene` 基线同步，使用 resolver 测试验证 tool schema、真实 URL 返回和平台错误透传。
- [x] 2.2 为 tool 增加显式用户分享意图约束：分享/公开/生成链接/发给他人请求可调用，普通写文件、预览、总结和任务完成不得发布；用会话/Runtime 测试验证普通请求不产生记录、显式请求能完成发布、重复 tool 请求可安全重试。

## 3. 会话共享地址管理 UI

- [x] 3.1 添加共享管理 API 类型、quick/workspace scope 适配和共享列表 store，默认不预取；用前端 API/store 测试验证分页、当前 scope 隔离、旧请求结果丢弃和请求失败可重试。
- [ ] 3.2 实现可复用的右侧共享地址抽屉，包含打开后懒加载、每次打开刷新、加载/空/错误/分页状态、复制反馈和撤销确认/忙碌/失败恢复；用组件测试验证抽屉关闭时不请求、慢请求不重复触发、复制失败可恢复和撤销成功后更新状态。
- [ ] 3.3 在快速会话和项目工作区会话顶部接入共享地址入口，只传稳定 scope ID/type 并保持现有聊天挂载与路由切换行为；用两个页面的集成测试验证入口存在、当前会话隔离和切换会话不会显示旧列表。

## 4. 公开文章预览

- [ ] 4.1 添加匿名公开预览路由和文章页面，读取公开快照并安全渲染标题、Markdown 结构、代码块、表格和安全链接；用页面/API 测试验证无需登录访问、无效/撤销/过期链接、脚本/事件属性/危险 URL 被清洗。
- [ ] 4.2 完成端到端共享链路验收：在 quick session 和 workspace session 中由用户明确要求分享文件，tool 返回地址，抽屉能懒加载查询并复制地址，匿名页面能打开快照；运行前后端 focused tests、Runtime tests、前端 build、后端测试和 `openspec validate session-article-sharing --strict`。

## Workflow follow-up

- 所有任务完成后执行 plan-implementation consistency audit、`code-review-spec`、backend/frontend domain review、per-task audit，并逐项修复后重新验证。
- 每个 task 通过 per-task audit 后立即标记完成并按 commit skill 创建原子提交，再合并回 `develop` 并执行 worktree closure gate。
- 最终审计通过后归档 `session-article-sharing` OpenSpec change，并确认 `develop` 包含全部任务。
