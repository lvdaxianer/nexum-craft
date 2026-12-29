# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime pins nexum-ai 1.3.1 and preserves explicit deny on goal activation

Runtime 与前端 SHALL 精确锁定 `nexum-ai` 版本为 `1.3.5`；目标模式权限 Broker 在评估请求及激活目标模式结算既有待审批请求时，SHALL 优先执行显式 `deny` 策略，仅对未命中 `deny` 的请求放行，并容忍并发已结算的重复回复。

#### Scenario: Runtime and frontend lock nexum-ai 1.3.1
- **WHEN** 检查 `nexum-runtime/package.json` 与 `frontend/package.json` 的依赖声明
- **THEN** 两者的 `nexum-ai` 均精确为 `1.3.5`

#### Scenario: Activating goal mode denies explicitly denied pending requests
- **WHEN** 目标模式激活且该 Session 存在命中显式 `deny` 策略与其他未命中 `deny` 策略的 pending 权限请求
- **THEN** 命中 `deny` 的请求以 `deny` 结算，其余请求以 `allow_once` 结算

#### Scenario: Concurrently settled permission request does not fail activation
- **WHEN** `activateGoalMode` 回复某 pending 请求时收到 `code` 为 `not_found` 的 `NexumPermissionError`
- **THEN** 忽略该条并发冲突并继续结算其余请求
