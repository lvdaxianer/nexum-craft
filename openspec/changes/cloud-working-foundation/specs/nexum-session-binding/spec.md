# Spec Delta

## Purpose

为云端工作台建立稳定的业务会话绑定和恢复契约，使页面刷新、断线、换设备或 Nexum Runtime 重启后仍能找回同一会话，并把 Runtime 权限收敛在平台服务端。

## ADDED Requirements

### Requirement: Session bindings are owned by the platform service

系统 SHALL 在服务端持久化项目、工作区、场景或 Delivery Round 与 Nexum 会话的绑定关系；浏览器不得直接持有 Runtime 管理权限或 Runtime 管理凭据。

#### Scenario: Browser opens a bound session

- **WHEN** 已认证用户请求可访问工作区的会话入口
- **THEN** 平台服务端校验边界后返回会话摘要和受控消息/事件访问方式，不返回 Runtime 管理凭据

#### Scenario: Reject a foreign session binding

- **WHEN** 用户使用其它平台或其它工作区的标识请求会话
- **THEN** 系统返回未找到或无权限错误，不泄露会话内容

### Requirement: Session policy follows the selected scenario

系统 SHALL 对 AI 问答项目维护一个长期主会话，并对代码交付项目将每个 Delivery Round 绑定到一个独立会话；同一交付轮次的阶段复用该会话。

#### Scenario: Reopen a QA project

- **WHEN** 用户刷新、换设备或重新登录 AI 问答项目
- **THEN** 系统返回原长期主会话，而不是创建新会话

#### Scenario: Create a new delivery round

- **WHEN** 用户在代码交付项目中创建新的 Delivery Round
- **THEN** 系统创建并绑定一个新的会话，需求分析到部署验收阶段均复用该会话

### Requirement: Session recovery exposes durable state

系统 SHALL 为绑定会话保存消息发送幂等标识、事件序号恢复位置、执行状态和模型配置快照，并为断线客户端支持从指定事件位置继续读取。

#### Scenario: Resume after an SSE disconnect

- **WHEN** 客户端携带最后收到的事件序号重新连接
- **THEN** 平台按单调序号补发缺失事件并继续发送心跳，不重复提交消息

#### Scenario: Recover after Runtime restart

- **WHEN** Nexum Runtime 重启且业务绑定仍存在
- **THEN** 平台重新校验或恢复 Runtime 会话，向客户端返回可继续操作的会话状态或明确的恢复失败原因
