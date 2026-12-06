# Spec Delta

## MODIFIED Requirements

### Requirement: Ordered events can resume after reconnect

系统 SHALL 以有序事件序号提供当前 Session 的 SSE 事件流，并支持调用方从最后已确认序号继续订阅；事件、消息和执行状态必须存放在 Runtime 配置的 PostgreSQL 持久化边界内。

#### Scenario: Subscribe from a sequence cursor

- **WHEN** 浏览器带 `afterSequence` 重新建立事件订阅
- **THEN** 系统只发送该序号之后的事件，并保持事件顺序

#### Scenario: Runtime restarts during a run

- **WHEN** Nexum Runtime 在 Agent 执行期间重启
- **THEN** 系统从 PostgreSQL 保留的消息、执行状态和事件继续恢复，允许轮次继续或进入可诊断失败状态

## ADDED Requirements

### Requirement: Nexum bridge URLs are absolute

系统 SHALL 将 Session 和 Delivery 的 Nexum bridge 地址解析为包含协议和 origin 的绝对 URL，再交给 Nexum client、Chat Protocol adapter 和 SSE 事件订阅器。

#### Scenario: Browser creates a session adapter

- **WHEN** 浏览器在当前 origin 下创建工作区 Session adapter
- **THEN** adapter 使用形如 `http://host/api/v1/.../nexum` 的绝对 URL，历史、状态、消息和事件订阅均可发起

#### Scenario: Browser reconnects to the event stream

- **WHEN** Nexum client 进行 SSE 重连或从 sequence cursor 恢复
- **THEN** URL 构造成功，不出现 `Failed to construct 'URL': Invalid URL`，并继续使用当前认证请求头
