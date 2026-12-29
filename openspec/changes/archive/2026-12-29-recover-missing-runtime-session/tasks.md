# Tasks

## 1. Runtime Session 兼容恢复

- [x] 1.1 先用失败测试固定 `NEXUM_SESSION_NOT_FOUND` 的类型化识别、工作区绑定恢复成功/失败、并发 compare-and-set 和孤儿清理行为；再实现 Gateway、SessionBindingService 与 Repository 变更，并更新受影响规格测试，验证命令为 `mvn -q -f backend/pom.xml -Dtest='SessionBindingRecoveryTest,HttpNexumSessionGatewayTest,SessionBindingRepositoryTest' test`

## Workflow follow-up

- 完成代码审查清单、后端可靠性与日志边界检查，并运行相关测试及完整后端测试。
- 通过 OpenSpec 严格校验后提交任务分支，合并回 `develop`，执行合并后验证，再归档变更。
