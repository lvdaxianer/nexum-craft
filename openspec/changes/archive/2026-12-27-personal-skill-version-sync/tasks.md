# Tasks

## 1. User-scoped Skill version and session synchronization

- [x] 1.1 编写并通过用户版本、同步短路、事务边界、Runtime 失败恢复和前端重进状态的 RED/GREEN 测试；实现版本表/迁移、个人 Skill 变更递增、会话版本保存、事务外 Runtime 对账、超时约束、API/前端契约和文档更新。

## Workflow follow-up

- 集成分支：`develop`
- 任务分支：`fixes/✅BUG-056-T1--会话同步版本与超时`
- 本任务是一个跨后端领域、会话同步 API 与前端状态的原子契约；由于三者共享同一版本字段和同步响应，避免并行代理对同一接口/实体产生冲突，采用主代理直接实现。
- 完成实现、审查、可靠性/交互/日志边界/项目卫生检查和全量验证后归档本 OpenSpec 变更。
