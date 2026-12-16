# Design

## Context

See `proposal.md` for the incident and user impact. 当前审计仓储使用带可选 `keyword` 和 `result` 参数的 JPQL 原生字符串查询；在 PostgreSQL 中，空的未类型化参数参与 `lower`/`concat` 表达式时会被推断为 `bytea`，导致默认列表请求失败。

## Goals / Non-Goals

**Goals:**

- 让空筛选条件在 PostgreSQL 和 H2 测试环境使用同一套稳定查询语义。
- 保留现有分页上限、结果筛选、平台隔离、认证授权和统一响应包装。
- 用自动化测试锁定默认无筛选查询的数据库兼容性。

**Non-Goals:**

- 不改变审计表结构、迁移版本或公开路由。
- 不放宽审计接口权限，也不改造其他同类查询。

## Decisions

1. **在服务边界把空可选筛选归一化为空字符串。** 查询通过空字符串判断“未筛选”，避免把未类型化 `NULL` 直接放入 PostgreSQL 字符串函数；这比在每个 SQL 表达式中增加数据库专用类型转换更容易保持跨数据库兼容。
2. **保持查询仍由仓储层分页执行。** 不将全量审计记录加载到内存后再筛选，确保既有页大小上限和数据库排序/分页能力不退化。
3. **新增真实仓储查询回归测试。** 服务单元测试无法发现 PostgreSQL 参数推断问题，因此测试覆盖 Spring Data 查询执行路径；H2 测试同时验证结果契约，运行日志用于确认 PostgreSQL 实例恢复。

## Risks / Trade-offs

- [Risk] 空字符串判断会让空白筛选被视为未筛选 → 服务层继续统一 trim，并将空白归一化，避免把空白当作有效关键字。
- [Risk] JPQL 查询仍需兼容 H2 与 PostgreSQL → 只使用标准字符串表达式，不引入 PostgreSQL 专用 cast；同时保留跨数据库测试。

## Migration Plan

无需数据库迁移。部署应用代码后，默认审计查询即可恢复；若回滚应用代码，数据库结构无需回滚。
