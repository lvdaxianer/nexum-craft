# Design

## Context

See `proposal.md` for the motivation and externally visible behavior. 当前 Spring Boot 使用 Spring Data JPA、Flyway 和平台范围实体；`dev/prod` 数据源是由环境变量提供的 PostgreSQL，测试使用 H2。SQLite 目前只用于 `nexum-runtime`，因此本次为 POC 增加独立的 `poc` profile，不改变生产数据库路径。

前端 API client 已统一处理 `/api/v1` 前缀，project、workspace、dashboard 和 coding 模块已有页面契约，但后端对应的项目、工作区和聚合 Controller 尚未存在。模型模块已经存在默认字段、服务方法和 UI 操作，需要先完成 breaking contract 清理。

## Goals / Non-Goals

**Goals:**

- 让模型、项目、工作区、快照和工作台使用同一平台范围和统一错误契约。
- 让项目模型绑定成为持久化不变量，而不是前端临时状态或默认模型推导。
- 让工作区文件和中间产物落到配置的 workspace root，数据库保存资源元数据和相对路径。
- 让本地 POC 可以用 SQLite 启动，测试仍可用 H2，生产继续使用 PostgreSQL。
- 通过后端契约测试和前端 store/page 测试证明真实接口和空/错状态。

**Non-Goals:**

- 不迁移生产 PostgreSQL 到 SQLite。
- 不在本次改动中删除历史模型默认列；这些列由迁移兼容保留，但不再被实体、请求、响应和查询使用，避免 SQLite/PostgreSQL 破坏性 DDL 差异。
- 不实现通用任意 shell；终端只开放受控命令集合，并将工作目录限制在 workspace root。
- 不重写现有交付状态机；工作区只提供真实资源和状态，交付继续复用 delivery 模块。

## Decisions

### 1. 用项目级显式模型 ID 替代平台默认模型

Project 表保存 `text_model_id` 和 `multimodal_model_id` 两个标量 ID；服务层通过当前平台、启用状态和类型查询校验，响应时再组装模型摘要。选择标量 ID 而非 JPA `@ManyToOne`，是为了避免跨模块实体图和懒加载在 Controller 序列化时泄露平台资源；数据库仍增加外键或等价约束，删除已引用模型返回冲突。

备选方案是保留默认模型并允许项目覆盖，优点是兼容旧请求，缺点是项目配置不完整时仍可能隐式改变执行模型，违反显式选择要求，因此不采用。

### 2. 同一 change 分成四个后端资源边界和一个前端清理边界

- model：只负责模型目录、凭据、探测和启停。
- project：负责项目资料和两个模型绑定。
- workspace：负责工作区、任务和快照资源。
- dashboard/coding：分别提供聚合读模型和 workspace root 内的文件/终端操作。
- frontend：store 只负责 API 状态，mock transport 仅在测试显式启用。

每个 Controller 只映射一个业务模块，错误通过现有 `GlobalExceptionHandler` 统一转换，不在 Controller 复制请求审计日志。

### 3. POC 使用独立 SQLite profile，生产保持 PostgreSQL

新增 `application-poc.yml`，使用 `jdbc:sqlite:${NEXUM_POC_DB_PATH:./runtime/nexum-craft.sqlite}`、SQLite JDBC 和 Hibernate 社区 SQLite dialect；`SPRING_PROFILES_ACTIVE=poc` 时启用 Flyway 和本地文件数据库。`application-dev.yml`、`application-prod.yml` 保持现有 PostgreSQL 约定，避免部署环境被隐式切换。

新增业务表的迁移使用 PostgreSQL/H2/SQLite 都能执行的基础 DDL。旧 `is_default`、`default_slot` 列先保留为历史兼容列，应用层不再映射它们；待所有旧部署完成升级后再单独做数据库清理迁移。

### 4. 文件和中间产物使用 workspace root + 相对路径

工作区创建时在配置的 root 下创建资源目录。文件 API 只接受规范化后的相对路径或服务端生成的文件 ID，服务层使用 `root.resolve(relative).normalize()` 并确认结果仍以 root 开头。数据库只保存相对路径、摘要、文件大小和更新时间，避免数据库膨胀并支持后续迁移到对象存储。

快照在 POC 中保存工作区文件清单和内容归档到 root 下的快照目录，数据库保存快照元数据；恢复时先校验归属和路径，再在事务外执行文件替换，失败时不更新数据库状态并返回可重试错误。

### 5. 任务状态采用持久化状态机和乐观锁

workspace task 记录 `queued/processing/completed/failed/cancelled`、进度、消息和版本号。取消只允许 queued/processing，重试只允许 failed/cancelled；更新带 `@Version`，并在服务层检查当前状态，防止重复点击或并发请求覆盖状态。

### 6. Dashboard 从资源聚合，不新增静态活动 fixture

统计从项目、工作区和任务表聚合；最近项目从项目更新时间排序；活动记录从项目/工作区/任务的更新时间和状态变化构造有限的展示 DTO。这样无需复制一套活动写模型，同时页面刷新能反映真实数据。列表接口使用现有分页 DTO 和最大 page size 约束。

### 7. 代码工作台保留现有前端路由契约

后端实现现有 client 已使用的路径：

- `GET /api/v1/workspaces/{id}/coding`
- `PUT /api/v1/workspaces/{id}/files/{fileId}`
- `POST /api/v1/workspaces/{id}/terminal`

不另造 `/coding/files/{path}` 路由，以减少页面联动；file ID 在服务端解析为工作区内相对路径。终端只允许白名单命令，工作目录固定为工作区 root，输出截断到配置上限并脱敏。

### 8. 前端 HTTP 模式使用空初始状态

project、workspace、dashboard、coding store 在 `isHttpApiMode` 下使用空数组/空对象初始化，页面 mount 时调用 API；mock 模式仍可使用 fixture 以维持单元测试独立性。接口失败时保留已加载数据并展示错误和重试，不把 fixture 作为 fallback。

## Risks / Trade-offs

- [Risk] SQLite 只适合单实例 POC，文件锁会限制并发写入 → `poc` profile 明确标注本地验证用途，生产继续 PostgreSQL，并在 README 说明切换方式。
- [Risk] 旧默认列残留可能让数据库看起来仍有默认概念 → 应用实体/API/查询完全移除默认字段，并在 API 文档标明历史列不属于公共契约；后续版本再清理列。
- [Risk] 文件系统和数据库不是同一事务 → 先写临时文件、原子 rename，再提交元数据；失败时保留临时文件清理记录，不把未完成文件标为成功。
- [Risk] 终端白名单无法覆盖所有开发命令 → POC 只支持已声明命令，拒绝未知命令并返回可读错误，不以放开 shell 换取便利。
- [Risk] 历史 mock 测试依赖 fixture 初始值 → 通过 HTTP/mock 模式开关保留测试隔离，同时新增真实 API contract test，禁止页面运行时默认进入 mock。

## Migration Plan

1. 先部署不含默认字段的新模型代码；历史默认列保留，旧数据继续可读。
2. 执行项目、工作区、任务和快照表迁移；新项目 API 从上线起要求两个模型 ID。
3. 启用 `poc` profile 时创建本地 SQLite 文件；生产环境继续使用现有 PostgreSQL 配置。
4. 前端升级后先加载模型，再允许提交项目创建；页面首次加载只显示真实接口状态。
5. 验证项目创建、刷新、工作区创建、快照、文件保存和交付入口后，再考虑删除历史默认列。

回滚策略：前端可回滚到上一版本，但新建项目记录已要求模型 ID，因此旧版本若不理解新字段只能停止创建而不应生成半成品；后端回滚前保留新增表和列，避免数据删除。默认列清理不在本次发布中执行，确保代码回滚不需要逆向 DDL。

## Open Questions

无。命令白名单、workspace root 配置、SQLite POC profile 和现有 coding 路由已在本设计中固定，后续变化需要重新评估规格和任务拆分。
