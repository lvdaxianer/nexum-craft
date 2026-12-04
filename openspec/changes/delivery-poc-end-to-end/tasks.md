# Tasks

## 1. 交付领域持久化与状态机

- [x] 1.1 先为需求材料、交付轮次、六阶段状态、版本制品和前一版本引用编写 service/domain 单元测试（RED），覆盖空材料、越级推进、重复写入和版本冲突；验证测试在实现前按预期失败
- [x] 1.2 新增 Flyway 交付领域迁移以及 JPA entity/repository，保存 material、round、artifact、review 和 execution/deployment evidence；验证 `mvn test` 的迁移/上下文测试通过且 `ddl-auto=validate` 不报错
- [x] 1.3 实现交付状态机服务，提供创建轮次、读取快照、生成/版本化制品、审核、测试和部署状态转换，并在事务中执行 workspace/round/version/前置阶段校验；验证第 1.1 项测试全部转绿
- [ ] 1.4 增加交付领域错误码、幂等键、审计事件和敏感字段脱敏日志；验证重复请求不产生重复制品，异常响应符合现有 `ApiErrorResponse`/traceId 契约
- [x] 1.5 为持久化和状态机补充 API 契约测试/数据库集成测试并记录运行方式；验证 `mvn -q -Dtest='*Delivery*' test` 通过，且文档说明失败状态会保留证据

## 2. 交付 REST 契约与执行 API

- [x] 2.1 先为 delivery controller 编写 MockMvc RED 测试，覆盖创建轮次、快照、制品生成、审核、测试、部署和健康检查的成功/鉴权/冲突响应；验证测试在 controller 实现前失败
- [x] 2.2 实现 `/api/workspaces/{workspaceId}/deliveries` 及轮次、artifact、review、execution 子资源，复用现有认证、平台范围和错误处理边界；验证第 2.1 项转绿并确认跨 workspace 访问被拒绝
- [x] 2.3 为 Nexum bridge 预留受保护的 session 创建、恢复、消息和 SSE 入口，校验 delivery round 与 session 的关联；验证无权限、过期 round、未知 session 均返回稳定错误码
- [x] 2.4 编写 `apis/delivery.md`，明确请求/响应字段、状态机、幂等/version 头、错误码、SSE reconnect 的 `afterSequence` 和本机 POC 示例；验证文档中的 curl 示例可由契约测试覆盖

## 3. Nexum Runtime、SQLite 与模型注入

- [x] 3.1 先为 `NexumRuntimeFactory` 编写 Bun 单元测试（RED），断言可用模型在 `createLocalRuntime` 前构造为 ModelPort、不可用模型不会创建 session、SQLite 路径可恢复；验证测试在 factory 实现前失败
- [x] 3.2 在独立 Nexum Bun 服务中实现模型配置解析、`createOpenAICompatibleModelPort({ config, modelID })`、`createLocalRuntime({ model, persistence, ... })` 和认证配置；验证运行时实例化时已绑定指定 model id，且不依赖创建后的普通更新接口
- [x] 3.3 接入 `createSqlitePersistence`/SQLite database path、session/message/event recovery 与 sequence 读取，建立 round ↔ Nexum session 映射；验证重启服务后同一 session 的历史和 `afterSequence` 事件可恢复
- [x] 3.4 实现 Chat Protocol HTTP/SSE bridge 和客户端 adapter，统一历史、prompt、continue、cancel、permission/event 语义；验证真实 adapter 的协议测试通过，事件序号严格递增且断线重连不重复丢失
- [ ] 3.5 增加 Nexum 服务启动、健康检查、关闭和敏感配置说明；验证 Bun >= 1.4.4、SQLite 文件权限、token、端口缺失时快速失败，配置示例可按文档启动

## 4. 固定本机测试与部署闭环

- [x] 4.1 先为受控执行器编写 RED 测试，断言只允许仓库固定的 `mvn test`、`npm run test:unit`、`mvn package`、`npm run build`，拒绝客户端任意命令；验证非法命令和超时场景测试先失败
- [x] 4.2 实现测试执行器，保存命令白名单、工作目录、exit code、时间、摘要、截断日志和失败证据；验证 `mvn test` 与 `npm run test:unit` 的执行结果进入对应 round execution
- [x] 4.3 实现本机隔离部署目录，将后端 jar、前端 dist 和 manifest 复制到 round 目录，并用 `index.html`、jar、manifest 做健康检查；验证部署失败不会标记完成，成功必须同时满足 build 与 health check
- [x] 4.4 将测试/部署执行接入 delivery 状态机，禁止跳过测试、重复占用中的执行和未经审核的部署；验证 service/controller 集成测试覆盖完整顺序与失败重试
- [x] 4.5 增加本机 POC 启停与清理说明，记录 PostgreSQL 业务数据和 Nexum SQLite 中间产物路径；验证从固定需求材料创建 round 到 deployment accepted 的脚本化 smoke test 通过

## 5. 前端从内存 mock 切换真实契约

- [x] 5.1 先为 delivery API adapter/store 编写 RED 测试，覆盖快照加载、生成/审核/执行动作、乐观版本冲突和错误展示；验证测试在 adapter 实现前失败
- [x] 5.2 实现前端 delivery API client、DTO 映射和 store 持久化同步，保留六阶段 UI 模型但移除其事实状态的内存生成逻辑；验证现有 DeliveryWorkbench 页面单元测试与 API adapter 测试通过
- [x] 5.3 将 AgentChatSurface 的 mock adapter 替换为真实 Chat Protocol adapter，支持历史加载、SSE 增量、reconnect、cancel 和 permission 事件；验证真实协议 mock server 测试通过且 adapter 不绕过 bridge 鉴权
- [x] 5.4 将 workspace material 从 localStorage 映射到后端 material API，并让刷新/重新进入工作区恢复同一 round；验证 WorkspaceDetail、DeliveryWorkbench、ChatSurface 的组件测试和 typecheck 通过
- [x] 5.5 增加 `VITE_DELIVERY_MODE=api|mock` 配置、失败态和 loading/retry 交互，不改变默认 API 契约；验证 `npm run typecheck`、`npm run test:unit` 和 `npm run build` 通过

## 6. 端到端验收与交付

- [x] 6.1 编写跨服务 smoke test：需求材料 → Nexum session → PRD/OpenSpec/开发/测试/部署制品 → 人工审核 → 固定测试 → 本机部署 → 健康检查；验证所有阶段、版本、执行证据和 session id 可查询
- [ ] 6.2 增加重启恢复测试，分别重启 Spring 与 Nexum 服务并从数据库/SQLite 恢复 round、artifact、消息和 SSE sequence；验证不重复生成、不丢消息、不绕过审核
- [x] 6.3 更新 backend/frontend README 与本机环境样例，明确 PostgreSQL、H2 测试、Nexum SQLite、中间产物目录、模型配置、启动顺序和回滚方式；验证新环境按文档可完成一次 smoke test
- [x] 6.4 执行全量质量门禁、审阅 OpenSpec 与实现一致性并修复问题；验证 `openspec validate delivery-poc-end-to-end --strict`、后端全量测试、前端 typecheck/unit/build 和端到端 smoke test 全部通过

## Workflow follow-up

- 按 development-workflow 完成逐任务代码审查、日志/后端可靠性/REST 文档门禁和任务审计。
- 在任务 worktree 提交中文 Conventional Commit，随后以 `--no-ff` 合并回 `develop`。
- 合并后重新检查原始工作区，恢复此前保存的用户未提交前端改动；不删除原始 stash，除非确认已安全恢复。
- OpenSpec 验证通过后归档 change，并再次验证归档结果。
