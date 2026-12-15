# nexum-runtime-bridge Specification Delta

## ADDED Requirements

### Requirement: Quick session Runtime access uses the platform session boundary

系统 SHALL 为独立快速会话提供 `/api/v1/sessions/{sessionId}/nexum/**` 同源代理；代理 SHALL 根据平台会话归属和 Runtime Session ID 校验请求，浏览器不得直接访问 Runtime 管理端口。

#### Scenario: Authorized quick session access

- **WHEN** 当前用户访问自己活动快速会话的历史、状态、消息或事件
- **THEN** Spring 通过服务端 Runtime 凭据转发请求，并只允许该会话的 Runtime Session ID

#### Scenario: Foreign or archived quick session access

- **WHEN** 用户访问其他用户会话，或对已归档会话发送 prompt、终端或文件写入请求
- **THEN** 平台拒绝请求，不返回会话内容或执行资源写操作

### Requirement: Quick session Fork preserves Runtime message history

系统 SHALL 通过 Runtime 提供的 Fork 能力创建新的 Runtime Session，并复制源会话的完整 canonical message history；目标会话 SHALL 使用新的工作目录和新的 Session ID。

#### Scenario: Fork a quick session

- **WHEN** 平台为活动快速会话调用 Fork
- **THEN** Runtime 返回独立 Session，目标 Session 可读取与源会话相同的历史消息，后续消息互不影响
