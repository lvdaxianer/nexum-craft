# 模型与项目真实接口闭环设计

## 背景

当前前端已经完成需求文档到交付入口的页面闭环，但模型广场、项目创建、工作台和项目工作区仍存在两类契约问题：

1. 模型配置仍以“每种类型一个默认模型”为中心，不能表达同一种类型的多个候选模型。
2. 项目、工作区和工作台在页面初始化时仍使用 fixture，后端也没有对应的持久化查询接口。

本次变更把模型选择从隐式默认改成项目级显式绑定，并把页面运行时的数据源统一切换为后端真实接口。Spring Boot 生产继续使用 PostgreSQL；本地 POC 增加独立 SQLite profile，使用现有 Spring Boot、JPA 和 Flyway 机制，不引入新的业务存储服务。

## 目标

- 模型广场不再存在默认模型概念，同一 `ModelType` 可以创建多个模型。
- 新建项目必须分别选择一个 `text-generation` 模型和一个 `multimodal` 模型。
- 后端在项目创建和更新时校验模型存在、属于当前平台、已启用且类型匹配。
- 工作台、项目列表/详情、工作区列表/详情及代码工作台均以真实 API 返回为准。
- 项目、工作区、快照和工作台聚合数据在 SQLite 中持久化，刷新页面后仍可恢复。
- 保留 mock transport 仅用于前端单元测试，不让页面运行时以 fixture 作为真实数据兜底。

## 非目标

- 本次不解决 SQLite 的高并发扩展和多实例共享问题。
- 本次不重做页面视觉设计，只补齐必要的模型选择、加载、空态和错误态交互。
- 本次不新增独立的模型路由策略或自动模型 fallback。
- 本次不改变已经完成的交付领域状态机和 Nexum bridge 行为。

## 领域规则

### 模型

- 有且只有两种模型类型：`text-generation`、`multimodal`。
- `platform_id + model` 继续保持唯一，避免相同模型标识重复配置。
- `type` 不参与唯一约束，同一种类型可以存在任意多个模型。
- 模型仍可启用或停用；停用模型不能被新项目绑定。
- 移除 `isDefault`、`defaultSlot`、设置默认接口和所有“默认模型”错误分支。
- 应用层通过 Flyway/实体契约移除默认字段的使用；历史默认列先兼容保留，避免 SQLite 与 PostgreSQL 的破坏性 DDL 差异，后续单独清理。

### 项目

- 项目持久化 `text_model_id` 和 `multimodal_model_id`。
- 两个模型 ID 都是必填项，不再从默认模型推导。
- 模型必须属于当前平台、状态为启用，并且类型与字段匹配。
- 项目创建失败时不产生半成品项目记录。
- 项目列表和详情返回两个模型的 ID 及可展示摘要，避免前端再次猜测绑定关系。

### 工作区与工作台

- 工作区属于项目，所有工作区查询和变更都必须校验项目/平台边界。
- 工作区元数据、任务状态、快照元数据存入 SQLite。
- 工作区文件和中间产物保存在配置的 workspace root 下，数据库只保存相对路径、摘要和状态；路径必须经过 root 规范化校验，禁止越界访问。
- 工作台统计由项目、工作区和任务真实数据聚合，不再使用静态计数。
- 已有交付流程继续作为执行入口；新增的项目/工作区接口只负责提供真实资源和状态，不复制交付状态机。

## API 契约

所有接口沿用现有 `/api/v1` 前缀、认证、平台范围和统一错误响应。

### 模型

- `GET /api/v1/models`
- `POST /api/v1/models`
- `PUT /api/v1/models/{id}`
- `DELETE /api/v1/models/{id}`
- `POST /api/v1/models/{id}/enabled`
- `POST /api/v1/models/{id}/probe`

模型请求和响应不再包含 `isDefault`；`POST /api/v1/models/{id}/default` 删除并返回未找到路由的错误。

### 项目

- `GET /api/v1/projects`
- `GET /api/v1/projects/{id}`
- `POST /api/v1/projects`
- `PUT /api/v1/projects/{id}`
- `DELETE /api/v1/projects/{id}`

创建/更新请求至少包含：`name`、`description`、`type`、`source`、`textModelId`、`multimodalModelId`。响应包含项目基本信息、模型摘要和工作区数量。

### 工作区

沿用前端已有契约并补齐后端实现：

- `GET /api/v1/workspaces?projectId={id}`
- `GET /api/v1/workspaces/{id}`
- `POST /api/v1/workspaces`
- `POST /api/v1/workspaces/{id}/clone`
- `POST /api/v1/workspaces/{id}/tasks/{taskId}/cancel`
- `POST /api/v1/workspaces/{id}/tasks/{taskId}/retry`
- `DELETE /api/v1/workspaces/{id}`
- `GET /api/v1/workspaces/{id}/snapshots`
- `POST /api/v1/workspaces/{id}/snapshots`
- `POST /api/v1/workspaces/{id}/snapshots/{snapshotId}/restore`

### 工作台与代码工作台

- `GET /api/v1/dashboard/stats`
- `GET /api/v1/dashboard/projects`
- `GET /api/v1/dashboard/activities`
- `GET /api/v1/workspaces/{id}/coding`
- `PUT /api/v1/workspaces/{id}/coding/files/{path}`
- `POST /api/v1/workspaces/{id}/coding/terminal`

代码接口沿用现有前端路由：`GET /workspaces/{id}/coding`、`PUT /workspaces/{id}/files/{fileId}`、`POST /workspaces/{id}/terminal`；只允许访问当前工作区 root 内的路径，终端执行使用受控命令集合，不接受任意宿主机路径。

## 前端行为

- 模型卡片移除默认标签、设置默认按钮和关联禁用删除限制。
- 模型表单移除默认复选框；新建和编辑只提交模型自身配置。
- 新建项目页在提交前加载启用模型，分别显示两类必选选择器；任一类型没有可用模型时显示明确提示并阻止提交。
- 项目创建请求携带两个模型 ID；表单提交期间锁定提交按钮，失败时保留用户输入并展示后端错误。
- dashboard、project、workspace、coding store 在 HTTP 模式下以空状态启动，只由 load API 填充；不能把 fixture 当作接口失败时的隐式 fallback。
- mock transport 和 fixture 仅由单元测试显式启用，测试继续覆盖成功、空数据、加载失败和提交校验场景。

## 事务、错误与恢复

- 项目创建、更新及工作区创建使用单事务；模型校验失败或持久化失败时回滚。
- 重复创建使用现有资源唯一约束返回稳定冲突错误，不覆盖已有资源。
- 不存在资源返回统一 not-found 错误；跨平台资源访问不泄漏资源是否存在。
- 文件操作失败不修改工作区数据库状态；快照恢复先校验快照归属，再原子更新文件和状态。
- 所有新增 Controller 遵循统一请求审计和 traceId 错误响应，不在 Controller 重复记录请求审计日志。

## 实施顺序

1. 先移除模型默认契约并补充后端/前端回归测试。
2. 新增项目领域、数据库迁移和双模型校验，接通新建项目页。
3. 新增工作区和快照持久化接口，去掉工作区页面的运行时 fixture。
4. 新增 dashboard 聚合和 coding API，去掉工作台/代码工作台的运行时 fixture。
5. 补齐 API 文档、mock transport 测试契约和端到端验证。

## 验收标准

1. 模型广场可以创建两个或以上同类型模型，页面和 API 均不存在默认模型字段或操作。
2. 新建项目在未选择两类模型时不可提交；选择错误类型、停用模型或其它平台模型时后端拒绝。
3. 创建项目后刷新项目列表仍能看到两个绑定模型。
4. 从项目创建工作区后，工作台和工作区页面只显示后端返回的数据；刷新页面数据不丢失。
5. 工作区快照、代码文件和交付入口使用真实 API，错误和空状态可恢复。
6. 后端 `mvn test`、前端类型检查、单元测试和生产构建全部通过；OpenSpec 验证通过。
