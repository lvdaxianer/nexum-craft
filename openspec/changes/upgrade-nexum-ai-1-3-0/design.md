# Design

## Context

`nexum-ai@1.3.0` 在 Core 的 `verifyNexumGoalTerminal` 中要求：只要 Session 存在 `created`/`active` 状态的 Goal 且 Runtime 未注入 `goalVerifier`，就直接把 Goal 更新为 `blocked` 并抛出 `NexumGoalVerificationError`。本平台所有新建会话均强制 `goalMode: true`，Chat Surface 也提供 Goal 查询与替换能力，因此升级必须显式提供业务验收器。上游 `1.3.0` 未导出默认模型验收器工厂，需由平台组合层实现。

同时，`1.3.0` 默认权限 Broker 的 `activateGoalMode` 会把该 Session 所有 pending 请求直接以 `allow_once` 结算，不检查 `deny` 策略；我们的包装器通过 spread 继承该方法，若不覆盖会破坏“显式拒绝优先”。模型配置由 Spring 在 Runtime 启动后异步同步，验收器不能在启动时绑死临时 `model` 参数。

## Goals / Non-Goals

**Goals:**

- 两个包精确锁定 `nexum-ai@1.3.0`，保留现有锁版本与 npm lockfile 工作流。
- 保留目标模式显式 `deny` 优先，覆盖 `evaluate` 与 `activateGoalMode` 两条路径。
- 提供基于动态模型配置的单次模型 Goal 验收器，输出严格 JSON 解析结果，失败恢复有界，取消信号不被吞掉。
- 桥接层最小放行 `GET /api/experimental/nexum/attachment-limits`，其余元数据路径保持原有边界。
- 前端保留原生 ChatSurface 的输入框与交互协议，仅移除冲突的旧样式覆盖并补透传保障。

**Non-Goals:**

- 不 fork 或 patch `node_modules/nexum-ai`。
- 不修改 `NexumRuntimePathPolicy` 对非白名单元数据路径的拒绝策略，不新增 Spring Controller。
- 不新增环境变量名，不改附件上传协议或前端自定义聊天窗口。

## Decisions

### Decision: 自定义 `activateGoalMode` 逐条复核策略并委托 `fallbackBroker.reply`

包装器覆盖 `activateGoalMode(sessionID)`：先调用 `fallbackBroker.list(sessionID)` 获取 pending 请求，读取一次策略列表，对每个请求按与 Core 相同的字段（`sessionID`、`action`、`resource`、`requiresExplicitConsent`）调用 `evaluateNexumPermissionPolicy`，显式 `deny` 回复 `deny`，其余回复 `allow_once`。回复使用 `fallbackBroker.reply`，保证内部 pending Map、持久化交互记录与 Promise resolve 一致。若某条请求已被并发回复导致 `NexumPermissionError` 且 `code === "not_found"`，忽略该单条冲突；其他错误向上抛出。

备选方案是直接调用上游默认 `activateGoalMode`，但它绕过 `deny` 策略，已排除。

### Decision: 用 `createNexumConfiguredModelPort` 构建动态模型验收器

新建 `src/goal-verifier.ts` 导出 `createDeliveryGoalVerifier({ modelConfig, timeoutMs? })`，内部使用 `createNexumConfiguredModelPort({ config: modelConfig, registry: createNexumIntegrationProtocolRegistry() })`。该端口每次 `prompt` 都重新读取默认模型定义或当前配置，天然兼容 Spring 启动后的模型同步与后续切换，也兼容无 bootstrap model 启动。

验收器输入包含 Goal 的 `objective`、`successCriteria`、最近一次 `progress`，以及剔除 `system` 角色后最近 24 条消息（每条最多 1500 字符、总体有界）的执行摘要。系统提示词要求模型只输出 JSON：`status`（`passed`/`incomplete`/`failed`）、`summary`、`evidence`、`recoverable`。解析时兼容 Markdown 代码围栏，提取 JSON 对象并严格校验枚举与非空 `summary`，非法字段拒绝并走有界恢复分支。

有界恢复说明：`1.3.0` 的 `scheduleGoalRecovery` 在 `execution.attempt >= min(execution.maxAttempts, maxRecoveryAttempts)`（默认 `maxRecoveryAttempts = 3`）时会结算 `recovery_exhausted` 并把 Session 标记为 `failed`，因此返回 `status: "incomplete", recoverable: true` 不会无限循环。超时通过组合 `input.signal` 与本地超时定时器实现；当 `input.signal.aborted` 为 true（调用方取消）时原样抛出异常，绝不转成 `incomplete`。

### Decision: 桥接白名单只新增一个精确 GET 元数据路径

`NexumRuntimePathPolicy.READ_ONLY_METADATA_PATHS` 新增精确路径 `/api/experimental/nexum/attachment-limits`，仅 `GET` 放行。`loadInteractions` 请求 `/api/experimental/nexum/session/{id}/interactions`，已被三个 Bridge Service 的 `SESSION_PATH` 正则覆盖且校验会话归属，无需放宽 `SESSION_PATH`。

### Decision: 恢复原生输入框高度并透传新协议方法

`AgentChatSurface.vue` 删除 `height: 38px`、`min-height: 36px`、`max-height: 160px` 覆盖，让上游 `.nexum-chat-composer textarea` 的 `var(--nexum-chat-composer-height, 96px)` 生效。前端所有 `{ ...adapter }` 包装器天然透传 `loadInteractions` 和 `loadAttachmentLimits`，用单测锁死避免后续包装器丢失方法。E2E stub 补齐这两个接口的响应。

## Risks / Trade-offs

- [Risk] Goal 验收每次执行收尾增加一次模型调用与延迟。→ Mitigation: 仅在有 active/created Goal 时由 Runtime 触发，输入有界截断，设置默认 60 秒超时，输出限制短 JSON。
- [Risk] 模型返回非 JSON 导致 Goal 反复恢复。→ Mitigation: 严格解析失败映射为有界 `incomplete`，由上游最大恢复次数兜底终止；取消信号单独识别不进入恢复。
- [Risk] 新 composer 固定 96px 改变抽屉内底部布局高度。→ Mitigation: 抽屉内容区使用 flex 自适应高度，仅移除 textarea 高度锁死并在 E2E 断言实际计算高度。
- [Risk] `policyStore.list()` 返回全量策略导致跨会话误判。→ Mitigation: `evaluateNexumPermissionPolicy` 内部已按 `scope === "global" || rule.sessionID === request.sessionID` 过滤。

## Migration Plan

无需数据迁移。先合并运行时与前端代码，部署时重启 `nexum-runtime`（Bun）与 Spring Boot 后端，浏览器刷新获取新前端 bundle。回滚方式是将两个包的依赖与适配提交整体回退并重启服务，已持久化的权限策略与消息格式保持兼容。

## Open Questions

None.
