# Spec Delta

## ADDED Requirements

### Requirement: Runtime pins nexum-ai 1.3.0 and preserves explicit deny on goal activation

Runtime 与前端 SHALL 精确锁定 `nexum-ai` 版本为 `1.3.0`；目标模式权限 Broker 在评估请求及激活目标模式结算既有待审批请求时，SHALL 优先执行显式 `deny` 策略，仅对未命中 `deny` 的请求放行，并容忍并发已结算的重复回复。

#### Scenario: Runtime and frontend lock nexum-ai 1.3.0
- **WHEN** 检查 `nexum-runtime/package.json` 与 `frontend/package.json` 的依赖声明
- **THEN** 两者的 `nexum-ai` 均精确为 `1.3.0`

#### Scenario: Activating goal mode denies explicitly denied pending requests
- **WHEN** 目标模式激活且该 Session 存在命中显式 `deny` 策略与其他未命中 `deny` 策略的 pending 权限请求
- **THEN** 命中 `deny` 的请求以 `deny` 结算，其余请求以 `allow_once` 结算

#### Scenario: Concurrently settled permission request does not fail activation
- **WHEN** `activateGoalMode` 回复某 pending 请求时收到 `code` 为 `not_found` 的 `NexumPermissionError`
- **THEN** 忽略该条并发冲突并继续结算其余请求

### Requirement: Runtime configures a bounded model-backed goal verifier

Runtime SHALL 注入基于当前默认模型配置的 `goalVerifier`，不得依赖启动时固定的临时模型实例；验收器 SHALL 根据目标、成功条件与有界截断的执行消息输出模型验收结论，模型调用超时或输出非法 JSON 时 SHALL 返回 `incomplete` 且 `recoverable: true` 的有界恢复结果，调用方取消时 SHALL 原样抛出异常。

#### Scenario: Goal verifier passes verified goal
- **WHEN** 当前模型配置可用且模型输出合法 JSON 且 `status` 为 `passed`
- **THEN** 验收器返回 `status: "passed"` 与清洗后的摘要和证据

#### Scenario: Malformed verifier output recovers with bound
- **WHEN** 模型输出无法解析为合法验收 JSON 或发生非取消类调用错误
- **THEN** 验收器返回 `status: "incomplete"` 且 `recoverable: true` 的结果，交由上游最大恢复次数兜底

#### Scenario: Caller cancellation is never converted to incomplete
- **WHEN** 验收请求的外部 `AbortSignal` 已取消
- **THEN** 验收器抛出取消异常，不返回 `incomplete`

### Requirement: Bridge and adapters support interaction and attachment limit reads

Runtime Server SHALL 将既有 `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` 映射为单文件上限 `attachmentMaxFileBytes` 且不新增环境变量；Spring 桥接 SHALL 允许 `GET /api/experimental/nexum/attachment-limits` 并继续拒绝非 GET 方法，会话级 `interactions` 请求 SHALL 通过既有会话归属校验转发；前端适配器包装器 SHALL 保留 `loadInteractions` 与 `loadAttachmentLimits`。

#### Scenario: Attachment limits metadata path is GET-only allowed
- **WHEN** 调用 `NexumRuntimePathPolicy.isReadOnlyMetadataPath` 校验 `/api/experimental/nexum/attachment-limits`
- **THEN** `GET` 返回 true，`POST` 返回 false

#### Scenario: Wrapped adapter exposes protocol extensions
- **WHEN** 会话包装适配器被调用 `loadInteractions(sessionID)` 或 `loadAttachmentLimits()`
- **THEN** 调用透传到基础适配器对应方法并返回原始结果

### Requirement: Chat surface uses native composer sizing in focus drawer

会话聚焦抽屉及主会话页 SHALL 复用同一原生 `AgentChatSurface` 组件且不写死 textarea 高度覆盖，使 ChatSurface 1.3.0 原生 `--nexum-chat-composer-height`（默认 96px）与轮播提示样式生效。

#### Scenario: Focus drawer renders native composer height
- **WHEN** 打开会话聚焦抽屉并测量原生聊天输入框的计算高度
- **THEN** 输入框高度不受旧 38px 覆盖限制，默认处于 90 至 104 像素区间
