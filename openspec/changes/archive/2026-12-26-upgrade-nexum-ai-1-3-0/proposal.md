# Proposal

## Why

`nexum-ai` 已发布 `1.3.0`，而平台运行时与前端仍锁定在 `1.2.0`。新版本引入 Goal 完成前的业务验收器契约（未配置时会把目标直接置为阻塞并报错）和 Goal 激活时批量结算待审批权限的行为，默认实现均不满足平台“显式拒绝优先、新建会话默认开启目标模式”的安全约束；同时 Chat Surface 的附件限制读取与 96px 自适应输入框也需要桥接与样式适配。

## What Changes

- 将 `nexum-runtime` 与 `frontend` 的 `nexum-ai` 精确依赖从 `1.2.0` 升级到 `1.3.0` 并同步两份 lockfile。
- 扩展目标模式权限 Broker：保留评估时的显式 `deny` 优先，并让 `activateGoalMode` 在结算既有 pending 请求前逐条检查显式 `deny` 策略，同时容忍并发已结算的幂等冲突。
- 在 Runtime 组合层配置基于当前动态默认模型的 Goal 验收器：按成功条件与截断后的执行记录做模型验收，解析严格 JSON，超时或临时解析/调用失败返回有界恢复（`incomplete` 且 `recoverable: true`），用户主动取消时原样抛出。
- 在 Server 组合层把现有 `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` 同时映射到 1.3.0 的单文件上限 `attachmentMaxFileBytes`，不新增环境变量。
- 在 Spring 桥接只读元数据白名单放行 `GET /api/experimental/nexum/attachment-limits`，验证会话级 `interactions` 与 Goal 路径可转发，并补前端适配器 `loadInteractions`/`loadAttachmentLimits` 透传测试。
- 移除 `AgentChatSurface` 写死的 38px 输入框高度覆盖，恢复 ChatSurface 原生 96px 输入框与轮播提示，并同步版本相关文档。

## Capabilities

### New Capabilities

<!-- None: this change extends an existing Runtime bridge capability. -->

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 升级底层依赖版本，补充 Goal 激活权限保护、Goal 业务验收、附件限制只读桥接与原生 Chat Surface 兼容契约。

## Impact

- 运行时：`nexum-runtime/package.json`、`package-lock.json`、`src/runtime-factory.ts`、`src/server.ts`、`src/goal-mode-permission-broker.ts`、新增 `src/goal-verifier.ts` 及对应 Bun 测试与 README。
- 后端：仅调整 `NexumRuntimePathPolicy` 白名单常量与 `HttpNexumSessionGateway` 过时注释，不新增 Controller 或环境变量。
- 前端：`frontend/package.json`、`package-lock.json`、`AgentChatSurface.vue`、适配器包装测试与 `session-focus-dock` E2E。
- 文档：同步 `apis/delivery.md`、`apis/audit.md`、`apis/session-management.md`（如含白名单说明）、`docs/operations/physical-machine-deployment.md` 中的 `nexum-ai` 版本说明。
