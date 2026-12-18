# Tasks

## 1. 会话归档恢复与永久删除

- [x] 1.1 在会话服务、Controller、仓储和 Runtime/工作区清理边界内新增“仅归档可永久删除”的幂等删除流程，并同步会话 API 文档；范围限定为 `backend/src/main/java/com/nexumcraft/platform/session/**`、关联工作区清理服务和 `apis/session-management.md`，排除项目多仓库与上传改造；验证会话服务单测覆盖活动会话拒绝、归档删除成功、磁盘清理失败可重试和重复删除，文档覆盖 `ConversationSessionController` 每个对外路由。
- [ ] 1.2 在归档列表和会话 store/API 中增加恢复与永久删除的可靠交互；范围限定为 `frontend/src/modules/session/**` 归档相关页面、列表、store、API、mock 和测试，排除项目创建页面；验证 Vitest 覆盖确认框、pending 禁用、恢复回活动列表、删除成功增量移除和失败保留上下文。
## 2. 多 Git 仓库项目来源

- [ ] 2.1 增加项目仓库配置持久化、旧单仓库兼容映射和服务端校验；范围限定为项目 domain/repository/migration/service/web 与 `platform/project-multi-repository`、`scenario-project-creation`、`session-source-preparation` 契约，排除会话删除和资料上传；验证后端测试覆盖目录名派生、重复/越界拒绝、旧数据读取和状态幂等。
- [ ] 2.2 将项目初始化和来源准备扩展为按仓库顺序执行的独立状态，保留成功仓库并只重试失败仓库；范围限定为 project provisioning、session source preparation 和相关 prompt/tool 边界，排除前端样式重构；验证后端/Runtime bridge 测试覆盖 A/B 成功 C 失败、目标目录冲突和重复进入不重复准备。
- [ ] 2.3 将项目创建页改为可添加多个 Git 仓库的表单，自动展示 `git/<repo-name>`，并同步 store/API/mock；范围限定为 `frontend/src/modules/project/**` 创建流程和测试，排除工作区资料上传；验证 Vitest 覆盖前后端仓库、分支、删除仓库、提交 payload 和错误恢复。
- [ ] 2.4 更新 `apis/projects.md` 与 `apis/session-source-preparation.md`，覆盖多仓库请求/响应、兼容字段、失败状态和重试；验证每个受影响 Controller 的模块文档覆盖完整。

## 3. 资源选项权限修复

- [ ] 3.1 调整模板、Prompt、Skill 的项目创建选项查询，使普通用户只读已发布可用资源，管理员写权限保持不变；范围限定为 marketplace/template option 查询与权限测试，排除资源发布流程重构；验证后端授权测试覆盖普通用户成功读取、不可用资源过滤和管理写接口 `403`。
- [ ] 3.2 修复项目创建页的错误反馈和 loading/重试状态，避免把普通用户可用资源查询显示为“无权限”；范围限定为 `ProjectCapabilityPicker`、项目创建页及相关 API/mock/tests；验证 Vitest 覆盖成功读取、403 管理操作和失败后保留输入并可重试。

## 4. 工作区资料上传

- [ ] 4.1 新增固定写入 `references/raw/` 的多文件资料上传 API、路径边界、原子落盘、同名冲突和同步 outbox；范围限定为 workspace service/web/repository、`platform/workspace-material-upload` 和 `workspace-resource-management`，排除终端上传移除；验证后端测试覆盖多文件独立结果、路径越界、同名冲突、失败重试和同步事件。
- [ ] 4.2 将工作区抽屉的原始材料占位上传改为真实资料上传，支持多文件、pending/success/failed/retry 和刷新后读取；范围限定为 `WorkspaceDrawer`、workspace API/store/mock/tests，排除终端组件；验证 Vitest 覆盖真实 API 调用、状态保留和失败重试。
- [ ] 4.3 更新 `apis/workspaces.md`，记录资料上传端点、multipart 参数、路径约束、错误码和同步语义；验证文档覆盖 `WorkspaceController` 受影响路由。

## 5. 移除终端上传

- [ ] 5.1 移除终端上传按钮、拖拽处理、前端 API、Mock、后端 Controller/Service 路由和相关测试，并保留终端其它命令能力；范围限定为终端上传链路，排除新的资料上传 API；验证前端/后端搜索无旧上传入口且相关测试通过。

## 6. 集成验证

- [ ] 6.1 在集成分支运行 OpenSpec 严格校验、前端类型检查/测试/构建、后端完整测试、API 文档覆盖检查和计划-实现一致性审计；验证所有验收标准都有可追溯证据且无未完成任务。

## Workflow follow-up

- 每个任务完成 RED/GREEN、领域审查、每任务审计后单独提交并合并回 `develop`。
- 所有任务完成后执行最终审计并归档 `session-project-workspace-lifecycle`。
