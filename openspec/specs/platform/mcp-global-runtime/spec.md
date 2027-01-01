# platform/mcp-global-runtime Specification

## Purpose
为 Nexum Runtime 提供平台级 MCP 配置同步和受控工具注册能力，使审核通过的 MCP 服务在所有 Agent 中一致可用，并在外部服务异常时保持会话可恢复。

## Requirements

### Requirement: Runtime reads only the platform active MCP set
Runtime SHALL 通过受保护的内部接口读取指定平台当前 `APPROVED` 且启用的 MCP 配置，并校验 Runtime 服务令牌、平台 scope、配置版本和响应 schema；浏览器不得直接调用该接口。

#### Scenario: Active configuration excludes pending resources
- **WHEN** Runtime 使用有效服务令牌请求平台有效 MCP 配置
- **THEN** 响应只包含当前平台中已审核、已启用且为当前版本的 MCP，不包含待审核、驳回、停用或其他平台资源

#### Scenario: Invalid internal request fails closed
- **WHEN** Runtime Token 缺失或无效、平台 scope 不匹配或响应 schema 无法校验
- **THEN** 平台拒绝本次同步，不把未验证配置注册到 Agent 工具目录，并返回稳定的服务鉴权或配置错误

#### Scenario: User session credentials are not required
- **WHEN** Runtime 使用配置的内部服务令牌请求 active-config
- **THEN** 请求不依赖浏览器用户 Session，不会因为没有用户 Access Token 而被拒绝，也不会创建或修改用户登录会话

### Requirement: Runtime synchronizes MCP configurations by revision
Runtime SHALL 在启动时加载有效 MCP，并按平台 revision 刷新；revision 未变化时不得重建连接，刷新失败时必须保留上一份有效注册表并暴露可诊断的 degraded 状态。

#### Scenario: Revision change replaces the active registry
- **WHEN** 平台 revision 变化且新配置可校验
- **THEN** Runtime 关闭被移除或替换的旧连接，注册新集合，并让后续 Agent 工具发现读取新集合

#### Scenario: Refresh failure keeps last known good set
- **WHEN** 平台接口超时、不可用或返回无效配置
- **THEN** Runtime 保留上一份有效 MCP 工具集合，标记同步 degraded，并允许后续有限重试恢复

### Requirement: MCP connections are bounded and isolated
Runtime SHALL 为每个 MCP 连接配置连接、读取和整体操作超时，并对可重试失败进行有限退避重试；单个 MCP 的失败、限流或异常不得阻塞或移除其他健康 MCP。

#### Scenario: Slow MCP is bounded
- **WHEN** MCP 服务不响应或持续超时
- **THEN** Runtime 在整体超时内结束该调用，停止超过上限的重试，并保持其他 MCP 和 Agent 主流程可用

#### Scenario: Authentication failure is not blindly retried
- **WHEN** MCP 返回认证失败、配置拒绝或不可解析响应
- **THEN** Runtime 将该 MCP 标记为不可用并记录安全诊断，不进行无界重试或反复创建连接

### Requirement: Discovered MCP tools are globally visible to Agent sessions
Runtime SHALL 将当前有效 MCP 发现的工具合并到 Agent 工具目录；新建和已有会话在同步完成后使用同一平台级集合，不要求额外的项目或工作区绑定。

#### Scenario: Approved MCP becomes available to every Agent
- **WHEN** 一个 MCP 审核通过并完成 Runtime 同步
- **THEN** 任一属于该平台的 Agent 会话工具目录均可发现该 MCP 的工具

#### Scenario: Disabled MCP is removed from new calls
- **WHEN** 已有 MCP 被停用或替换版本完成同步
- **THEN** Runtime 优雅关闭旧连接并阻止新的工具调用使用旧 MCP；正在执行的调用按既定超时/失败结果结束

### Requirement: Runtime MCP state is recoverable across restart
Runtime SHALL 在重启后从平台 active-config 重新构建 MCP 注册表，不依赖进程内状态；同步中断或单服务失败不得把平台资源错误标记为已成功。

#### Scenario: Restart restores approved MCPs
- **WHEN** Runtime 重启且平台仍有已审核启用的 MCP
- **THEN** Runtime 重新读取有效集合并恢复工具发现能力

#### Scenario: Partial recovery remains observable
- **WHEN** 只有部分 MCP 在重启后连接成功
- **THEN** 健康 MCP 可继续使用，失败 MCP 的状态、最后错误类别和下一次重试状态可被运维或管理页面识别
