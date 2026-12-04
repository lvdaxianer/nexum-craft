# Design

## Context

当前前端已经具备六阶段交付工作台的交互闭环，但交付状态、制品、审核和执行结果仍保存在浏览器内存中，刷新或更换浏览器后即丢失。Spring Boot 后端已经具备平台、组织、模型配置、统一错误和审计边界，但还没有交付领域的持久化模型与执行 API。

本次 POC 需要把一条固定工作区的真实链路跑通：从需求文档创建交付轮次，依次生成并审核 PRD、OpenSpec、开发、测试和部署/验收制品，执行固定测试与部署命令，并通过健康检查确认结果。同时，交互式生成需要接入 Nexum 的 Chat Protocol；Nexum 会话使用其 SQLite 持久化，模型必须在 Nexum Runtime 实例化时注入。

## Goals / Non-Goals

### Goals

- 在 Spring Boot 中持久化工作区、交付轮次、阶段制品、审核和执行证据。
- 保证六个阶段按顺序推进，并以数据库状态机拒绝越级、重复或过期写入。
- 为每个交付轮次建立一个可恢复的 Nexum Session，前端通过 Chat Protocol 访问历史、消息和事件。
- 在创建 Nexum Runtime 前解析并校验本轮使用的启用模型，把模型配置作为 Runtime 构造输入；模型不可用时不创建会话。
- 提供固定本机测试环境下可重复执行的测试、部署和健康检查入口。
- 将现有前端交付工作台从内存 mock 切换为后端 API，同时保留 mock 作为无后端开发回退。
- 用最小可审计日志和统一错误码支持问题定位。

### Non-Goals

- 本次不解决生产级多节点调度、任务队列、租户级隔离扩展和高并发优化。
- 本次不建设通用 CI/CD 平台，不允许客户端提交任意 shell 命令。
- 本次不引入对象存储；POC 制品正文先保存在关系库文本字段中。
- 本次不把 Nexum SQLite 当作业务事实库；交付状态和审计事实仍以 Spring/PostgreSQL 为准。
- 本次不实现任意模型的动态热切换；默认使用平台当前启用的模型配置，后续再扩展按轮次选择。

## Decisions

### 1. Spring/PostgreSQL 作为交付事实库

新增交付领域表，至少覆盖 material、round、artifact、execution/deployment evidence 和 review 信息。制品采用不可变版本记录，状态、版本号和前一版本引用由后端维护。交付轮次保存 `nexum_session_id`，但不复制 Nexum 的消息和事件明细。

这样可以让业务查询、审核、执行证据和审计都遵循现有 Spring 平台边界；Nexum 只负责会话消息、状态和事件持久化。

### 2. Nexum 作为独立 Runtime/Server 进程

POC 在本机以 Bun 启动 Nexum Server，使用 Nexum 自带 SQLite 持久化文件。Spring 通过受保护的 bridge 负责平台、工作区和交付轮次校验，再把会话标识映射到 Nexum；前端通过后端暴露的同源 Chat Protocol 入口访问，不直接拥有业务授权能力。

采用独立进程是因为 Nexum Runtime/Server 的目标运行时是 Bun，Spring Boot 仍保持 JVM 领域服务的职责。POC 暂不引入容器编排，但会把 SQLite 文件路径、认证 token 和端口纳入本机启动配置。

### 3. 模型在 Runtime 实例化时注入

创建 Nexum Runtime 前，由 Spring 的模型配置边界解析平台当前启用且可用的模型，生成 Nexum 所需的模型 port/config，并作为 Runtime 构造参数传入。Runtime 创建失败或模型校验失败时，整个会话创建请求失败，不留下半成品交付轮次。

首个 POC 只使用平台当前启用模型作为默认模型；不会在会话创建后再通过消息或普通更新接口“补设模型”，以避免会话已经绑定错误模型。

### 4. 数据库状态机驱动六阶段闭环

阶段顺序固定为 requirement → prd → openspec → development → testing → deployment。生成、人工审核、测试执行、部署执行和健康检查分别产生可追踪状态。所有写操作携带当前版本或幂等键，在事务中校验工作区、轮次、前置阶段和版本，冲突统一返回业务错误。

生成器和执行器先做成后端端口：POC 默认实现调用 Nexum 产生内容，以及调用固定的本机测试/部署脚本。客户端只能选择后端声明的动作，不能提交任意命令字符串。

### 5. POC 执行环境固定且可重复

仓库当前已经提供可复用的固定入口：后端使用 `mvn test` / `mvn package`，前端使用 `npm run test:unit` / `npm run build`。POC 的测试执行器只允许执行这组仓库脚本；部署执行器先构建后端 jar 与前端 dist，再把结果复制到按交付轮次隔离的本机部署目录，并用目录中的 `index.html`、jar 和部署 manifest 做健康检查。工作目录、超时和输出截断策略由后端配置决定。

执行结果保存 exit code、开始/结束时间、摘要、日志引用或摘要和健康检查结果。部署成功必须以健康检查成功为最终条件；失败执行保留证据，不自动伪造阶段完成。

### 6. API 与前端迁移保持兼容

Spring 提供交付聚合 REST API，另提供受保护的 Nexum Chat Protocol bridge。响应沿用现有 `ApiErrorResponse`、traceId 和分页/版本约定。前端先读取后端快照，再通过 API 触发生成、审核、测试和部署；现有 store 的六阶段展示模型只作为 UI 映射，不再作为事实来源。

前端通过环境开关选择 `api` 或 `mock` 模式。这样可以在后端逐步接通时保留现有页面开发能力，但默认集成测试使用真实 API。

### 7. 两套持久化之间只保存显式关联

Spring 记录 Nexum session id、创建时模型标识和最后同步序号；Nexum SQLite 记录会话、消息和事件。重启恢复时先由 Spring 校验交付轮次仍有效，再用 Nexum 的 recovery/events API 从保存的序号继续读取。任何跨系统不一致都记录可重试的状态，而不是直接删除业务记录。

## Risks / Trade-offs

- **两套数据库增加了关联复杂度。** 业务事实以 PostgreSQL 为准，Nexum 只存会话数据；通过 session id、sequence 和 traceId 关联，后续再补偿同步。
- **Bun/Nexum 进程增加本机启动依赖。** 启动脚本和健康检查明确检查 Bun、SQLite 文件路径、认证 token 以及 Nexum Server 可用性；不可用时接口返回明确错误。
- **制品正文先放关系库会限制规模。** POC 优先可恢复和易验证，后续可在不改变 artifact API 的情况下迁移到对象存储。
- **同步执行会占用 Spring 请求线程。** POC 先使用可观测的受控执行器，保存运行状态和超时；当流程稳定后再替换为队列/worker。
- **固定脚本降低通用性。** 这是为了先跑通闭环并避免命令注入；脚本通过版本化配置扩展，而不是把命令权限交给浏览器。

## Migration Plan

1. 增加 Flyway 迁移和交付领域实体、仓储、状态机服务及 REST API。
2. 增加 Nexum Bun 运行服务、SQLite 文件配置、健康检查和 Spring bridge；先用固定启用模型验证 Runtime 构造。
3. 为真实 API 增加契约测试和本机端到端测试，确认从需求材料到部署健康检查的全链路。
4. 将前端 delivery store 的读写替换为 API 适配器，并把 Chat Surface 切换到真实 Nexum Chat Protocol。
5. 保留 mock 模式作为回退；若后端不可用，UI 不删除本地开发能力，但集成环境默认关闭 mock。

回滚时可以关闭 API 模式并停止 Nexum 服务；已写入 PostgreSQL/SQLite 的 POC 数据保留，不做破坏性删除。

## Resolved Implementation Notes

- 仓库入口已经确认：后端 `mvn test` / `mvn package`，前端 `npm run test:unit` / `npm run build`。部署 POC 采用本机隔离目录作为目标，不启动长期驻留的生产服务。
- 当前 `nexum-ai` 类型声明明确支持 `createLocalRuntime({ model: ModelPort, persistence, ... })`、`createEmbeddedRuntime` 和 `createSqliteRuntime`；实现会把 `createOpenAICompatibleModelPort({ config, modelID })` 与 `createLocalRuntime({ model, ... })` 封装在 `NexumRuntimeFactory`，确保模型在 Runtime 实例化时注入。
