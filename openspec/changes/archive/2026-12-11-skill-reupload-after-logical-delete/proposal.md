# Proposal

## Why

Skill 已支持逻辑删除，但 `skill_resources(platform_id, normalized_name)` 的普通唯一约束仍然包含已删除行。删除后的历史资源因此会阻塞同名 Skill 重新上传，界面返回无业务上下文的“请求冲突”。

## What Changes

- 将 Skill 名称唯一性调整为只约束未逻辑删除的资源。
- 保留已删除 Skill 的主键、版本文件、版本记录和场景模板外键引用。
- 允许同平台同名的新 Skill 重新上传，同时继续拒绝两个未删除 Skill 使用同一规范化名称。
- 移除 JPA 实体上与数据库部分唯一索引不一致的普通唯一约束声明。

## Capabilities

### Modified Capabilities

- `platform/skill-marketplace`: 逻辑删除后的 Skill 名称可安全复用。

## Impact

- 新增 Flyway 数据库迁移，替换 Skill 名称唯一约束为 PostgreSQL 部分唯一索引。
- 更新 Skill 持久化映射和迁移回归测试。
- 不修改主键设计，不删除历史 Skill 数据或文件。
