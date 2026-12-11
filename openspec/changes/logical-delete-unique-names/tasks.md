# Tasks

## 1. 迁移与约束实现

- [x] 1.1 新增 PostgreSQL V31 迁移，将 Prompt、场景模板改为 `deleted=false` 部分唯一索引，并为项目恢复大小写不敏感的活动名称唯一索引；用迁移测试验证执行成功。
- [x] 1.2 新增 H2 V31 等价迁移，使用活动名称生成列保持测试数据库约束一致；用 test profile 的 Flyway 启动验证执行成功。

## 2. 回归验证

- [x] 2.1 先写并运行迁移级 RED 测试，覆盖 Prompt、场景模板和项目“删除后同名可创建、活动同名仍拒绝”，确认测试因 V31 尚未实现而失败。
- [x] 2.2 完成迁移后运行迁移级 GREEN 测试及相关后端测试，确认三类资源和 Skill 的名称唯一行为通过。
- [x] 2.3 完成 OpenSpec、代码审查和最终数据库约束审计，确认所有带 `deleted` 的实体不存在同类遗漏。

## Workflow follow-up

- 通过 OpenSpec verify 后执行 per-task audit、提交并合并回 `develop`。
- 完成全部任务后归档本次 OpenSpec change。
