# Proposal

## Why

目标模式已经表达了用户希望 Runtime 持续完成目标的意图，但当前 Core 只自动放行普通权限请求，访问工作空间外资源仍会暂停等待人工确认。该行为会让目标模式在关键工具调用处中断，无法满足连续执行目标任务的预期。

## What Changes

- 在目标模式下自动允许普通权限请求和工作空间外资源请求，不再创建待审批权限交互。
- 明确拒绝策略仍优先于目标模式自动放行。
- 非目标模式继续使用现有权限策略和逐次询问流程。
- 保留工具自身的路径校验、认证、超时和执行失败处理；本变更只调整权限审批决策。

## Capabilities

### New Capabilities

<!-- None: this change extends an existing Runtime bridge capability. -->

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 增加目标模式下权限请求自动放行的行为契约。

## Impact

- 修改 `nexum-runtime/src/runtime-factory.ts` 的 Runtime 组合方式。
- 新增目标模式感知的权限 Broker 适配器及其 Bun 单元测试。
- 不新增依赖、不修改公共 HTTP 路由、不修改前端目标模式开关。
