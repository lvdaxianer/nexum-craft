# Tasks

## 1. Migration version conflict

- [x] 1.1 编写迁移版本唯一性与已应用版本兼容性测试，并验证旧文件名下测试先失败。
- [x] 1.2 将工作区持久化迁移从 V14 重命名为 V13，保持 SQL 内容不变。
- [x] 1.3 通过后端启动验证、全量 Maven 测试、实现一致性审计和代码评审。

## Workflow follow-up

- 集成分支：`develop`
- 任务分支：`fixes/✅BUG-001-T1--修复迁移版本冲突`
- 当前变更为纯实现修复，未引入新的业务 capability，因此显式使用 `skip_specs: true`。
