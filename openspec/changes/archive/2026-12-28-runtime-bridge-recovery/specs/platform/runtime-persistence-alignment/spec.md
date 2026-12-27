# platform/runtime-persistence-alignment Specification

## Purpose

保证本地平台与 Nexum Runtime 连接到同一套 PostgreSQL 持久化边界，避免平台保存的 Session ID 在另一套数据库中不可见。

## ADDED Requirements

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

桥接发现 Runtime 返回不存在的已绑定 Session 时，SHALL 保留原绑定，不创建替代 Session，并返回稳定的 Runtime 不可用错误及可执行的数据库对齐原因。

#### Scenario: Bound Session is missing from the selected Runtime database

- **WHEN** 平台使用已保存 Session ID 请求 Runtime，Runtime 返回 `NEXUM_SESSION_NOT_FOUND`
- **THEN** 平台返回 `DELIVERY_NEXUM_UNAVAILABLE`，details.reason 指向数据库配置对齐和重启 Runtime，且不删除或重建原绑定
