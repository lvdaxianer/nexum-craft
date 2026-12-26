# Spec Delta

## ADDED Requirements

### Requirement: Goal mode automatically allows permission requests

Runtime SHALL 在目标模式下自动允许当前 Session 的权限请求，包括需要明确授权的工作空间外资源请求，且不得为这些请求创建待审批交互。

#### Scenario: Goal mode allows an ordinary permission request

- **WHEN** 目标模式 Session 发起未命中 allow 策略的工具请求
- **THEN** Runtime 返回 `allow` 并继续工具执行，不等待前端权限回复

#### Scenario: Goal mode allows access outside the workspace

- **WHEN** 目标模式 Session 发起被标记为需要明确授权的工作空间外资源请求
- **THEN** Runtime 返回 `allow` 并继续工具执行，不创建权限询问

### Requirement: Goal mode preserves explicit deny and normal mode behavior

Runtime SHALL 在目标模式自动放行前优先执行明确 `deny` 策略；非目标模式 SHALL 保持既有权限策略命中和未命中时的询问行为。

#### Scenario: Explicit deny wins in goal mode

- **WHEN** 目标模式 Session 的请求命中明确 `deny` 策略
- **THEN** Runtime 返回 `deny`，不得因目标模式改为允许

#### Scenario: Non-goal mode delegates to the existing broker

- **WHEN** 非目标模式 Session 发起未命中 deny 或 allow 的权限请求
- **THEN** Runtime 继续交给现有权限 Broker 处理，并保留待审批流程
