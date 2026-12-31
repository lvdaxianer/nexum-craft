# Design

## Context

`nexum-ai@1.4.0` 的公开导出与 `ChatProtocolAdapter` 接口保持兼容，`frontend` 和 `nexum-runtime` 升级后的 TypeScript 类型检查直接通过。Runtime 工厂继续使用 `createLocalRuntime` 注入自定义 `permissionBroker`、`goalVerifier`、显式 `automaticLoopPluginIDs` 和包装后的 `codingLoop.recover`；上游 Browser Runtime 为 opt-in，未配置 `browser` 时不创建浏览器会话或工具。

上游 1.4.0 的目标监督器与目标模式异常自恢复引入了两类非最终恢复事件序列：

1. 目标监督器延期（`verification_incomplete`、`no_progress`、`orchestration_waiting`）：发送 `session.recovery.pending`，随后发送 `run.settled`（`result: "recovery_waiting"`），由定时器自动发起同一 Execution 的下一次 `run.started`。
2. 目标模式可恢复异常（`recovery: "goal_mode"`）：`publishTerminalEvents` 依次发送 `run.failed`（或 `run.timeout`）、`session.recovery.pending`、`run.settled`（`result` 为 `failed` 或 `timeout`），其中最后的 `run.settled` 只挑选部分字段、不再携带 `recovery` 字段，随后 Session 短暂变为 `idle` 并调度恢复。

另外，`session.recovery.pending` 未包含在上游 `NexumEvent['type']` 联合类型与 `NEXUM_EVENT_TYPES` 元数据数组中，但 Core 实际发布、Server SSE 不过滤、ChatSurface 自身以字符串方式处理。

## Goals / Non-Goals

**Goals:**

- 前端与 Runtime 精确锁定同一 `nexum-ai@1.4.0`。
- 防止监控小卡片在恢复期间显示“已完成/失败”、提前关闭后台 SSE，防止误发失败系统通知或提前截断交付物生成。
- 保留不可恢复目标失败（`goal_supervisor` + `unrecoverable_failure`）、普通失败和取消事件的既有终态行为。
- 保留显式 `deny` 优先的目标权限 Broker 和现有桥接白名单。

**Non-Goals:**

- 不修改 `node_modules/nexum-ai` 发行产物，不为本升级补丁上游内部逻辑。
- 不启用 Browser Runtime、不引入 Playwright MCP/Browserbase 配置、不新增浏览器控制面代理白名单。
- 不改变 `requirement-orchestration` 插件的显式自动 Loop 策略，也不修改 `goalVerifier` 的模型验收提示词与超时策略。

## Decisions

1. **两个消费端统一精确 `1.4.0`。** 使用 `npm install --save-exact nexum-ai@1.4.0` 更新 manifest 与 lockfile，lockfile 中只有 `nexum-ai` 版本与完整性哈希变化，无间接依赖树漂移。

2. **共享纯判定 + 每订阅流跟踪器。** `frontend/src/utils/nexum-recovery-events.ts` 导出 `isNonFinalRecoveryEvent`（识别 `session.recovery.pending`、`result="recovery_waiting"`、带 `recovery="goal_mode"` 的失败事件）与 `createNexumRunRecoveryTracker`（额外用 `pendingRunIDs` 把紧随恢复信号的未带 `recovery` 字段的 `run.settled` 失败关联起来；`run.started` 或真实 `session.completed/failed/cancelled` 清除标记）。不把 `recovery="goal_supervisor"` 且 `reason="unrecoverable_failure"` 的事件归为瞬态，也不把 `session.failed` 归为瞬态。

3. **各消费端本地持有跟踪器实例。** 监控 Hub、每次完成通知订阅、每次交付物生成各自创建实例，避免多会话并发之间通过模块全局状态串扰。事件到监控补丁的纯映射拆分到 `frontend/src/modules/session-focus/progress-patch.ts`（由 `progress-hub.ts` 重导出兼容既有导入）；监控 Hub 的 `processEvent` 统一计算 `recovering`，据此输出 `RUNNING` 恢复文案并决定是否退出后台 SSE 循环；`session.recovery.pending` 同时触发一次快照刷新，以 5 秒轮询校准上游短暂 `idle` 窗口。

4. **桥接与安全边界保持不变。** 任务进度看板数据来自既有 `/state` 的 `orchestrations` 字段和 SSE `orchestration.task.updated` 事件；子代理目录/权限/结果接口均为父 Session 前缀路径，现有 `SessionNexumBridgeService` 白名单已覆盖。Browser 实验路由未启用，不加入 `NexumRuntimePathPolicy`。权限 Broker 继续先查 `evaluateNexumPermissionPolicy` 的 `deny`，与上游 1.4.0 完全访问规则优先级一致。

5. **兼容上游事件名类型缺口。** 对 `session.recovery.pending` 使用 `string` 类型变量比较（与上游 ChatSurface 和项目 `permission-notification-controller.ts` 的既有做法一致），不伪造上游类型声明。

## Risks / Trade-offs

- [上游 `goalVerifier` 返回非 `passed` 时监督器统一标记为 `incomplete` 并在指纹不变达到 3 次后进入 `no_progress`] → 保持现有 `createDeliveryGoalVerifier` 有界摘要；`no_progress` 不自动续跑，前端显示运行恢复/需注意而非误报完成，用户可继续介入。
- [同 `runID`（即 Execution ID）在目标恢复中被复用] → 跟踪器消费完匹配的 `run.settled` 即删除标记，并在下一次 `run.started` 显式重置，后续真正失败不会被吞掉（有测试覆盖）。
- [上游权限完全访问规则行为变化] → `applyPermissionMode` 非 `ask` 模式写入的全局 `*:*` allow 在 1.4.0 下会放行危险命令；显式 `deny` 与目标模式 `deny` 优先测试保持通过，并在 README 中明确记录。

## Migration Plan

1. 更新两个 npm manifest 与 lockfile 并确认 `npm ls nexum-ai --depth=0` 均为 `1.4.0`。
2. 部署/重启 Runtime 前按现有 README 执行 `npm ci` 清理旧产物与 Vite 缓存；上游数据库 migration 随 Runtime 启动执行（仅操作 `nexum_*` 表）。
3. 回滚时同时回退两个 manifest/lockfile、前端恢复适配代码与本规格到 `1.3.5`，重新 `npm ci` 并重启 Runtime 与前端。

## Verification

- Runtime：`npm ls nexum-ai --depth=0`、`bun run typecheck`、`bun test`。
- Frontend：`npm ls nexum-ai --depth=0`、`npm run typecheck`、`npm run test:unit`、`npm run build`。
- Backend 桥接回归：`mvn -Dtest='SessionNexumBridgeServiceTest,NexumRuntimePathPolicyTest,ConversationSessionNexumBridgeServiceTest,DeliveryNexumBridgeServiceTest,SessionMonitor*Test' test`（按实际存在的测试类调整）。
- OpenSpec：`openspec validate upgrade-nexum-ai-1-4-0 --strict` 与归档后主规格校验。
