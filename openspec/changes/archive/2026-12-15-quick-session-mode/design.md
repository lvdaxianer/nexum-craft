# Design

## Architecture

平台新增 `ConversationSession`、`ConversationSessionWorkspace`、`ConversationTag` 和关联表。快速会话工作区使用独立的临时工作区表和路径边界，不写入现有项目 `workspaces` 表；共享的目录注册、聊天协议和 Runtime 适配器通过新的会话边界复用，项目工作区 API 保持不变。

Spring 侧负责会话归属、标签、归档状态、分页和补偿清理；Nexum Runtime 负责 Session、消息历史和事件流。浏览器只通过 Spring 的 `/api/v1/sessions/{id}/nexum/**` 代理访问聊天协议。

## Data model

- `conversation_sessions`: `id`, `platform_id`, `owner_id`, `workspace_id`, `runtime_session_id`, `title`, `title_source`, `status`, `forked_from_id`, `last_message_at`, `version`, timestamps。
- `conversation_session_workspaces`: `id`, `platform_id`, `owner_id`, `name`, `workspace_type`, `branch`, `root_path`, `tags`, `status`, `archived`, `version`, timestamps。
- `conversation_tags`: `id`, `platform_id`, `owner_id`, `name`, `color`, timestamps；同一用户下名称大小写不敏感唯一。
- `conversation_session_tags`: 会话和标签关联，使用组合唯一约束。

会话和标签接口使用 UUID 资源标识，分页、搜索、标签和排序使用 query 参数。创建/Fork 的 body 只携带资源输入和幂等键。

## Lifecycle

创建流程由 `ConversationSessionService` 协调：生成平台会话 ID → 创建 `SESSION` 工作区目录 → 读取默认模型并创建 Runtime Session → 保存会话记录。补偿操作按反向顺序删除平台记录、Runtime Session 和工作区目录，并记录安全的审计结果。

Fork 流程先复制工作区，再调用 Runtime `/api/nexum/session/{id}/fork` 并指定新目录和标题；Runtime 已提供消息历史复制和 Fork 幂等能力。平台成功后复制标签并保存新会话；任一步骤失败都清理目标资源。

归档/恢复只变更平台状态和桥接权限，不删除 Runtime 历史。桥接服务按 `ConversationSession` 归属和状态校验请求路径，归档状态只允许读取历史和事件，不允许 prompt、终端或文件写入。

## Frontend composition

`SessionModePage` 负责路由状态、当前会话和异步生命周期；`SessionTagRail` 只接收稳定的筛选/标签 ID；`SessionListPane` 只接收会话 ID 列表并从 store 读取记录；`SessionChatPane` 只接收会话 ID 并创建同源聊天适配器。标签管理使用 Element Plus 的 Drawer/MessageBox/Input/Button primitives，不新建重复的弹层基础组件。

页面在 URL 中保存 `tag`, `q`, `page` 和 `session` 查询参数；刷新、前进后退和窄屏面板切换都保持当前上下文。列表刷新保留已有 DOM，使用稳定 ID 做增量合并。

## API outline

- `POST /api/v1/sessions`
- `GET /api/v1/sessions?tagId=&q=&page=&size=&sort=`
- `GET /api/v1/sessions/{id}`
- `PATCH /api/v1/sessions/{id}`
- `POST /api/v1/sessions/{id}/archive`
- `POST /api/v1/sessions/{id}/restore`
- `POST /api/v1/sessions/{id}/fork`
- `GET|POST|PATCH|DELETE /api/v1/session-tags...`
- `ANY /api/v1/sessions/{id}/nexum/**`

所有接口复用现有认证、统一错误响应、traceId 和审计边界；列表接口明确返回分页信息。

## Verification

先以失败测试验证数据约束、服务补偿、Fork 消息复制和前端交互；再实现最小生产代码。每个任务完成后执行模块测试、代码审查、前端交互审计、后端可靠性审计和 OpenSpec verify；最终执行 Maven、typecheck、unit、build、迁移校验和页面 smoke 验收。
