# 目标模式权限自动放行设计

## 背景

当前 Nexum Core 的 Goal Mode 只自动放行不需要明确授权的请求。工具访问工作空间外资源时会带上 `requiresExplicitConsent`，因此仍会创建待审批交互并暂停任务。

## 设计

在 `nexum-runtime` 的 Runtime 组合边界新增一个轻量权限 Broker 包装器：先读取当前 Session 的 `goalMode`，非目标模式直接委托现有 Core Broker；目标模式再使用持久化权限策略判断明确 `deny`，未拒绝时返回 `allow`，覆盖工作空间外请求。

包装器通过 `createLocalRuntime` 的 `permissionBroker` 注入，不修改 `node_modules` 中的 `nexum-ai` 发行包。工具执行器的路径、主机、认证、超时和失败处理保持不变。

## 验证

- 单元测试覆盖普通请求、工作空间外请求、明确拒绝、非目标模式委托和缺失 Session 的 fail-closed 行为。
- `bun run typecheck` 验证 Runtime 类型契约。
- `bun test src test` 验证 Runtime 全量测试。
