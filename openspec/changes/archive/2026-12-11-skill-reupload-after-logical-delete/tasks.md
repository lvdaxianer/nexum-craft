# Tasks

## 1. 同名重传约束修复

- [x] 1.1 增加 Flyway 迁移回归测试，验证已删除同名资源可共存、活动同名资源仍被拒绝。
- [x] 1.2 将普通唯一约束替换为 `deleted = false` 部分唯一索引，并移除实体上的不准确唯一约束声明。
- [x] 1.3 运行 OpenSpec、后端测试、构建和 PostgreSQL 运行态验证，确认上传接口不再返回冲突。

## Workflow follow-up

- 完成代码审查、提交并合并到 `develop`。
- 验证合并后的工作树和运行态结果后归档本次 OpenSpec change。
