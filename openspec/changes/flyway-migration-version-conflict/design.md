# Design

## Context

数据库 `flyway_schema_history` 已应用工作区持久化 V13 和 Skill 广场 V14，但源码目录同时存在两个 V14 文件。Flyway 在迁移解析阶段先发现重复版本，因而无法创建应用上下文。

## Decision

将 `V14__workspace_persistence.sql` 仅重命名为 `V13__workspace_persistence.sql`，不修改迁移 SQL 内容；新增资源级测试扫描 `db/migration/V*.sql`，断言 V13/V14 的文件名与已应用历史相符，并断言所有版本唯一。

## Verification

- 先以旧文件名运行 focused test，确认版本契约失败。
- 清理构建产物后运行 focused test，确认版本契约通过。
- 启动后端并检查 Flyway 不再报告重复版本。
- 运行后端全量 Maven 测试。
