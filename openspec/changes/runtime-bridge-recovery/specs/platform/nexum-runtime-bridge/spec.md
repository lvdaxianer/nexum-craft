# platform/nexum-runtime-bridge Specification

## Purpose

补充 Runtime 重启后既有 Session 不可见时的可诊断、可恢复桥接语义。

## MODIFIED Requirements

### Requirement: Ordered events can resume after reconnect

系统 SHALL 以有序事件序号提供当前 Session 的 SSE 事件流，并支持调用方从最后已确认序号继续订阅；事件、消息和执行状态必须存放在 Runtime 配置的 PostgreSQL 持久化边界内。平台侧 checkpoint 更新必须按平台和工作区原子地保持序号单调递增；已提交的 SSE 响应发生可恢复的 checkpoint 持久化失败时，不得再写入普通 JSON 错误。

#### Scenario: Subscribe from a sequence cursor

- **WHEN** 浏览器带 `afterSequence` 重新建立事件订阅
- **THEN** 系统只发送该序号之后的事件，并保持事件顺序

#### Scenario: Concurrent checkpoint updates

- **WHEN** 多个事件流请求为同一平台和 Session 并发确认事件序号，或重复确认已处理序号
- **THEN** 系统只保留最高已确认序号，较低或重复序号不回退状态，不因实体并发冲突终止事件流

#### Scenario: Checkpoint persistence fails after SSE response starts

- **WHEN** 事件流响应已经以 `text/event-stream` 提交后，平台 checkpoint 持久化发生可恢复失败
- **THEN** 系统继续转发当前事件流或安全关闭连接，不尝试将普通 JSON 错误写入已提交的 SSE 响应；客户端可使用最后已确认序号重新订阅

#### Scenario: Runtime restarts during a run

- **WHEN** Nexum Runtime 在 Agent 执行期间重启
- **THEN** 系统保留已持久化消息、执行状态和事件，恢复后允许轮次继续或进入可诊断失败状态

#### Scenario: Existing Session is missing from the Runtime persistence boundary

- **WHEN** 平台恢复已绑定 Session 时，Runtime 返回 `NEXUM_SESSION_NOT_FOUND`
- **THEN** 平台保留原绑定并返回可重试的 `DELIVERY_NEXUM_UNAVAILABLE`，details.reason 明确要求核对平台与 Runtime 的 PostgreSQL 配置，而不是创建新的 Session
