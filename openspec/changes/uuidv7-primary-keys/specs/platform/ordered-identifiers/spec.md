# Spec Delta

## Purpose

为平台内部资源提供不可枚举、可跨服务生成并大致按创建时间排序的标识，使项目、工作区、模型、会话绑定和交付记录在云端工作链路中能够安全传递和恢复。

## ADDED Requirements

### Requirement: Generated resource identifiers are UUIDv7

系统 SHALL 为所有生成型业务资源使用 RFC 9562 UUIDv7 标识，并以 PostgreSQL `uuid` 类型保存；新建资源不得依赖数据库自增序列分配主键。

#### Scenario: New persisted resource receives a UUIDv7

- **WHEN** 系统创建一个带生成型主键的业务资源
- **THEN** 返回的资源标识是合法 UUIDv7，且数据库列类型为 `uuid`

#### Scenario: Identifier is not numerically enumerable

- **WHEN** 客户端连续创建两个同类资源
- **THEN** 两个资源标识不再是可预测的连续整数，且客户端按字符串处理标识

### Requirement: UUIDv7 preserves creation-time ordering

系统 SHALL 使同一生成器产生的 UUIDv7 携带 Unix 毫秒时间，并在同一毫秒内使用单调序列保证连续生成结果按 UUID 字节排序不逆序。

#### Scenario: Identifiers from later milliseconds sort later

- **WHEN** 第一个资源在较早毫秒创建，第二个资源在较晚毫秒创建
- **THEN** 第二个 UUIDv7 按 PostgreSQL UUID 排序不早于第一个

#### Scenario: Same-millisecond generation remains monotonic

- **WHEN** 同一 JVM 在同一毫秒内并发生成多个标识
- **THEN** 生成结果唯一，按 UUID 字节排序与生成序列一致

### Requirement: Existing relationships survive identifier migration

系统 SHALL 在已有数据迁移后保持每条业务记录、内部外键、唯一约束和平台隔离关系不变，不得因主键类型变更丢失或重复业务数据。

#### Scenario: Migration preserves row and relation counts

- **WHEN** 对包含组织、项目、工作区、模型、会话绑定和交付记录的数据库执行迁移
- **THEN** 各表记录数不减少，所有内部外键均指向存在的 UUID 主键

#### Scenario: Migration is rerun safely

- **WHEN** Flyway 检查已完成的 UUID 迁移
- **THEN** 不重复生成标识、不重复改写关系，并保持 schema history 一致
