# Tasks

## 1. 模型契约移除默认逻辑

- [x] 1.1 先为模型服务和 Controller 补充“同类型多个模型可创建、请求/响应不含默认字段、停用/删除不受默认状态阻止”的失败测试；运行 `cd backend && mvn -q -Dtest=ModelManagementServiceTest,ModelControllerTest test`，确认测试因旧默认逻辑失败
- [x] 1.2 从 `ModelConfiguration`、`ModelConfigurationDraft`、`ModelRequest`、`ModelResponse`、`ModelManagementService`、`ModelConfigurationRepository` 和 `ModelController` 移除默认字段、默认方法、默认路由和默认保护；运行模型测试与 `cd backend && mvn -q test` 验证通过
- [x] 1.3 记录历史默认列兼容保留的数据库策略并更新 `apis/model-management.md`，明确默认字段不再属于公共契约；运行 `openspec validate model-project-real-api --strict` 和 API 文档覆盖检查

## 2. 模型广场前端契约

- [x] 2.1 先为 marketplace store、ModelCard、ModelFormDrawer 添加“同类型多模型、不显示默认操作、停用/删除不依赖默认状态”的失败测试；运行 `cd frontend && npm run test:unit -- --run src/modules/marketplace` 确认测试失败
- [x] 2.2 移除前端模型类型、表单、卡片、store、API client 和页面中的默认字段及默认请求，保留启停、删除、探测和筛选；运行 `cd frontend && npm run test:unit -- --run src/modules/marketplace && npm run typecheck` 验证通过

## 3. 项目后端与双模型绑定

- [x] 3.1 先为项目实体、服务和 Controller 添加创建成功、缺少模型、类型不匹配、停用模型、跨平台模型和重复请求场景的失败测试；运行 `cd backend && mvn -q -Dtest=ProjectControllerTest test` 确认测试失败
- [x] 3.2 新增项目表、项目实体/仓储/服务/Controller/统一错误映射，创建和更新事务内校验两个模型 ID 并返回模型摘要；运行项目测试、Flyway 测试和 `cd backend && mvn -q test`
- [x] 3.3 更新 `apis/project-management.md` 和前端项目契约样例，验证每个项目 Controller 路由均有请求、响应、错误和 curl 示例

## 4. 新建项目前端模型选择

- [x] 4.1 先为新建项目页和 project store 添加“两个模型均为必选、按类型过滤启用模型、接口失败保留输入”的失败测试；运行 `cd frontend && npm run test:unit -- --run src/modules/project/pages/ProjectCreatePage.spec.ts src/modules/project/stores/project.store.spec.ts` 确认失败
- [x] 4.2 接入 marketplace 模型列表，在创建表单中增加 `text-generation` 和 `multimodal` 两个必选选择器并提交模型 ID；运行项目单元测试、`cd frontend && npm run typecheck` 和生产构建验证通过

## 5. 工作区持久化与任务/快照

- [x] 5.1 先为工作区创建、按项目查询、详情、克隆和删除添加失败的 Repository/Service/Controller 测试；运行 `cd backend && mvn -q -Dtest=WorkspaceControllerTest test` 确认失败
- [x] 5.2 新增工作区、任务和快照迁移、实体、仓储和服务，建立项目范围校验、workspace root 目录创建和乐观锁状态转换；运行 `cd backend && mvn -q -Dtest=WorkspaceControllerTest test`
- [x] 5.3 实现任务取消/重试、快照创建/列表/恢复和路径边界测试，更新 `apis/workspace-management.md`；运行 `cd backend && mvn -q test` 并验证跨平台/跨工作区资源不会被访问

## 6. 工作区前端真实数据

- [x] 6.1 先为 workspace store 在 HTTP 模式下空初始化、列表/详情加载、任务动作、快照错误重试添加失败测试；运行 `cd frontend && npm run test:unit -- --run src/modules/workspace` 确认失败
- [x] 6.2 移除工作区页面运行时 fixture 初始化，保持 mock transport 只由测试显式启用，并让页面覆盖加载、空态、错误和重试；运行工作区测试、`cd frontend && npm run typecheck`

## 7. 工作台聚合真实接口

- [x] 7.1 先为 dashboard 统计、项目摘要、活动记录的真实聚合和空集合响应添加失败的 Controller/Service 测试；运行 `cd backend && mvn -q -Dtest=Dashboard*Test test` 确认失败
- [x] 7.2 实现 dashboard 查询服务和三个分页/统计接口，更新 `apis/workbench-management.md`；运行 dashboard 测试与 `cd backend && mvn -q test`
- [x] 7.3 移除 dashboard store 的 fixture 初始值和错误 fallback，补充空态/加载失败/重试测试；运行 `cd frontend && npm run test:unit -- --run src/modules/dashboard && npm run typecheck`

## 8. 代码工作台真实文件与受控终端

- [x] 8.1 先为工作区 root 路径校验、文件保存、越界路径拒绝、终端白名单和工作区访问边界添加失败测试；运行 `cd backend && mvn -q -Dtest=Coding*Test test` 确认失败
- [x] 8.2 实现现有 coding API 路由 `GET /workspaces/{id}/coding`、`PUT /workspaces/{id}/files/{fileId}`、`POST /workspaces/{id}/terminal`，使用 workspace root 和受控命令执行；运行 coding 安全测试与 `cd backend && mvn -q test`
- [x] 8.3 移除 coding store 的 fixture 初始文件、终端和 diff，改为 API 返回并覆盖保存失败/重试和空数据；运行 coding 单元测试、`cd frontend && npm run typecheck && npm run build`

## 9. SQLite POC profile 与完整接口文档

- [x] 9.1 添加 SQLite JDBC、Flyway/方言依赖和 `application-poc.yml`，补充 workspace root 配置及 README 启动说明；运行 `SPRING_PROFILES_ACTIVE=poc` 启动后端并确认 Flyway、JPA 和健康检查成功
- [x] 9.2 完善 `apis/model-management.md`、`apis/project-management.md`、`apis/workspace-management.md`、`apis/workbench-management.md` 与 `apis/frontend-transport.md`，验证文档路由覆盖所有新增/修改 Controller

## 10. 集成验收

- [x] 10.1 运行 `openspec validate model-project-real-api --strict --type change`、`cd backend && mvn -q test`、`cd frontend && npm run typecheck && npm run test:unit -- --run && npm run build`
- [x] 10.2 使用真实后端完成“创建两个同类型模型 → 选择两类模型创建项目 → 创建工作区 → 刷新工作台/工作区 → 保存文件/创建快照 → 进入交付入口”的 smoke 流程，并确认数据库和 workspace root 中数据可恢复

## Workflow follow-up

- 所有任务通过独立 per-task audit、代码审查和验证后，合并回 `develop`。
- 完成最终 OpenSpec 验证后归档 `model-project-real-api` change。
