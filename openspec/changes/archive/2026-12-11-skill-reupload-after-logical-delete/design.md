# Design

## Context

Skill 删除现在只写 `skill_resources.deleted=true`，仓储查询也只返回未删除资源。上传同名 Skill 时，服务层正确地创建新逻辑资源，但数据库普通唯一约束仍把旧的已删除行纳入冲突判断。

## Decisions

### 使用活动名称唯一性而不是修改主键

保留 `skill_resources.id` 作为单列主键。主键负责稳定标识和外键引用，不能把状态字段加入主键，否则会破坏版本表、场景模板关联和资源身份稳定性。

迁移删除原来的 `uk_skill_resources_platform_normalized_name` 约束，并按数据库方言创建只对未删除资源生效的唯一性实现。PostgreSQL 使用部分唯一索引：

```sql
CREATE UNIQUE INDEX uk_skill_resources_platform_normalized_name
    ON skill_resources (platform_id, normalized_name)
    WHERE deleted = FALSE;
```

测试 H2 使用等价的 `active_normalized_name` 派生列和唯一索引。两者都保证同一平台最多只有一个未删除资源占用规范化名称，而已删除历史行不会阻塞同名新行。迁移目录放在 `db/migration-h2` 与 `db/migration-postgresql`，由 profile 显式选择，避免 Flyway 递归加载两套同版本脚本。

### 保持上传服务的活动资源查询

上传服务继续只锁定未删除资源。活动资源同名上传沿用现有版本递增逻辑；已删除资源同名上传找不到活动资源，创建新的逻辑资源并从版本 1 开始，避免复活旧资源或改写历史关系。

### JPA 不声明普通唯一约束

部分唯一索引是数据库生命周期规则，不能用 `@Table(uniqueConstraints=...)` 表达。移除该实体声明，避免 Hibernate schema 工具或后续维护者误以为已删除行仍受普通唯一约束保护；唯一性由 Flyway 迁移负责。

## Risks / Trade-offs

- 已存在多个活动同名行时，迁移创建部分唯一索引会失败；这是应阻止发布并修复数据的安全行为。
- H2 迁移增加的派生列只存在于测试数据库；生产 PostgreSQL 不增加业务列，也不改变 JPA 实体映射。

## Migration Plan

1. 发布 V30，先删除旧普通唯一约束，再按数据库方言创建只覆盖 `deleted = FALSE` 的唯一索引。
2. 新旧应用代码均可读取该索引；旧代码上传同名已删除资源时数据库也会允许写入。
3. 若迁移失败，保持旧约束，不改变现有数据；处理活动重复数据后重试。
