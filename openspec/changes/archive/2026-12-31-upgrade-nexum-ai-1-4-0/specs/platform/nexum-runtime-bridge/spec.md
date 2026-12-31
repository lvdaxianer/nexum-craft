# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime pins nexum-ai 1.3.5 and preserves explicit deny on goal activation

Runtime 与前端 SHALL 精确锁定 `nexum-ai` 版本为 `1.4.0`；目标模式权限 Broker 在评估请求及激活目标模式结算既有待审批请求时，SHALL 优先执行显式 `deny` 策略，仅对未命中 `deny` 的请求放行，并容忍并发已结算的重复回复。

#### Scenario: Runtime and frontend lock nexum-ai 1.3.5
- **WHEN** 检查 `nexum-runtime/package.json` 与 `frontend/package.json` 的依赖声明
- **THEN** 两者的 `nexum-ai` 均精确为 `1.4.0`

#### Scenario: Activating goal mode denies explicitly denied pending requests
- **WHEN** 目标模式激活且该 Session 存在命中显式 `deny` 策略与其他未命中 `deny` 策略的 pending 权限请求
- **THEN** 命中 `deny` 的请求以 `deny` 结算，其余请求以 `allow_once` 结算

#### Scenario: Concurrently settled permission request does not fail activation
- **WHEN** `activateGoalMode` 回复某 pending 请求时收到 `code` 为 `not_found` 的 `NexumPermissionError`
- **THEN** 忽略该条并发冲突并继续结算其余请求

## ADDED Requirements

### Requirement: Frontend consumers distinguish non-final goal recovery from terminal outcomes

前端监控 Hub、运行完成系统通知与交付物事件消费 SHALL 将 `session.recovery.pending`、`run.settled`（`result="recovery_waiting"`）以及带 `recovery="goal_mode"` 的 `run.failed`/`run.timeout` 视为非最终恢复信号；对紧随恢复信号、同一 `runID` 且不携带 `recovery` 字段的 `run.settled` 失败也 SHALL 按非最终恢复处理。前端 SHALL 将 `session.recovery.pending` 及上述非最终失败事件后的监控状态投影为 `RUNNING`、保持后台事件订阅不中断、不发送失败系统通知且不提前结束交付物消费；对 `reason="unrecoverable_failure"` 的 `goal_supervisor` 失败及后续真正终态事件 SHALL 按真实终态处理。

#### Scenario: Goal supervisor recovery keeps monitor stream alive and status running
- **WHEN** 后台监控流收到 `session.recovery.pending`（`recovery="goal_supervisor"`）与 `run.settled`（`result="recovery_waiting"`）后继续收到同一 Session 的事件
- **THEN** 监控补丁状态保持 `RUNNING`、该后台流不被主动关闭，直到收到真正终态事件才结束

#### Scenario: Goal mode transient failure sequence does not emit premature failure notification or completion status
- **WHEN** 同一 `runID` 依次出现 `run.failed`（`recovery="goal_mode"`）、`session.recovery.pending`、`run.settled`（`result="failed"`）并在恢复后成功完成
- **THEN** 恢复阶段不发送失败系统通知、监控状态不误判为 `FAILED` 或 `COMPLETED`，最终成功只发送一次完成通知

#### Scenario: Unrecoverable goal supervisor failure remains terminal
- **WHEN** 收到携带 `recovery="goal_supervisor"` 与 `reason="unrecoverable_failure"` 的 `run.failed`、`session.failed` 与 `run.settled`
- **THEN** 监控 Hub 将状态投影为 `FAILED` 并结束该后台流，完成通知在已存在活动运行时按失败收口
