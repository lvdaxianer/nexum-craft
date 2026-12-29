# platform/runtime-persistence-alignment Specification

## Purpose

保证本地平台与 Nexum Runtime 连接到同一套 PostgreSQL 持久化边界，避免平台保存的 Session ID 在另一套数据库中不可见。

## Requirements

### Requirement: Local Runtime SHALL validate the selected platform database boundary

本地 Runtime 启动时若提供平台数据库 URL，SHALL 比较其主机、端口和数据库名与 `NEXUM_DATABASE_URL`；不一致时必须在监听 Runtime 端口前失败，并给出不包含凭据的诊断信息。

#### Scenario: Matching database URLs allow startup

- **WHEN** `NEXUM_PLATFORM_DATABASE_URL` 与 `NEXUM_DATABASE_URL` 的 PostgreSQL 主机、端口和数据库名一致
- **THEN** Runtime 继续执行数据库连接和 schema 初始化

#### Scenario: Mismatched database URLs fail before serving

- **WHEN** 两个数据库 URL 的主机、端口或数据库名不一致
- **THEN** Runtime 以非零状态退出，不监听业务端口，并提示检查 `NEXUM_DATABASE_URL` 与平台数据库配置；错误不得输出密码或完整 URL

### Requirement: Local startup instructions SHALL use one explicit persistence source

本地启动入口 SHALL 要求显式设置 `NEXUM_DATABASE_URL`，并在存在平台数据库配置时传入同一持久化边界用于校验；文档 SHALL 明确禁止为平台和 Runtime 随意使用不同的本地 PostgreSQL 数据库。

#### Scenario: Local Runtime launcher forwards the platform boundary

- **WHEN** 使用仓库提供的本地 Runtime 启动入口并同时设置 `SPRING_DATASOURCE_URL` 与 `NEXUM_DATABASE_URL`
- **THEN** 启动入口把平台数据库 URL 交给 Runtime 自检，并使用 `NEXUM_DATABASE_URL` 启动服务

### Requirement: Persistence mismatch diagnostics SHALL be safe and retryable

桥接发现 Runtime 返回不存在的已绑定 Session 时，SHALL 仅对明确的 Session 缺失执行受控恢复；恢复失败时保留原绑定并返回稳定的 Runtime 不可用错误及可执行原因。

#### Scenario: Bound Session is missing from the selected Runtime database

- **WHEN** 平台使用已保存 Session ID 请求 Runtime，Runtime 返回 `NEXUM_SESSION_NOT_FOUND`
- **THEN** 平台使用原工作区上下文、模型、Prompt 和 Skill 配置创建一个替代 Session，并以并发安全的方式更新当前工作区绑定；原绑定只有在替代 Session 创建并绑定成功后才被替换

#### Scenario: Missing Session recovery cannot create or bind a replacement

- **WHEN** Runtime Session 缺失但替代 Session 创建失败、绑定更新失败或请求并发已由另一请求恢复
- **THEN** 平台保留仍有效的原绑定或并发请求已经提交的唯一替代绑定，返回可重试结果，并清理无法成为绑定的替代 Session

#### Scenario: Non-missing Runtime failures are not treated as data drift

- **WHEN** Runtime 未启动、鉴权失败、数据库不可达、模型配置失败或返回非 `NEXUM_SESSION_NOT_FOUND` 的错误
- **THEN** 平台不创建替代 Session，沿用对应的稳定 Runtime/模型错误语义
