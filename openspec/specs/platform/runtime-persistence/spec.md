# platform/runtime-persistence Specification

## Purpose
为云端工作提供跨 Runtime 重启可恢复的 Nexum 会话存储，并以明确的数据库就绪状态保证服务不会在持久化不可用时接收会话请求。

## Requirements

### Requirement: Runtime persists Nexum state in PostgreSQL

系统 SHALL 使用平台配置的 PostgreSQL 数据库持久化 Nexum 的 Session、消息、执行状态、幂等记录和有序事件；Runtime 重启后必须从该数据库恢复这些状态。

#### Scenario: Runtime starts with a valid PostgreSQL database

- **WHEN** Runtime 使用有效的 PostgreSQL 连接配置启动
- **THEN** 系统完成连接检查和 Nexum schema migration 后才报告 ready，并使用该数据库创建和读取会话状态

#### Scenario: PostgreSQL is unavailable at startup

- **WHEN** Runtime 无法连接 PostgreSQL 或 migration 失败
- **THEN** 系统在监听业务端口前快速失败，并返回可诊断的配置或依赖不可用错误

#### Scenario: Runtime recovers after restart

- **WHEN** Runtime 重启后再次连接同一个 PostgreSQL 数据库
- **THEN** 系统可以读取重启前的 Session、消息、执行状态和事件序号，不创建重复的会话记录

### Requirement: Runtime database configuration is explicit and safe

系统 SHALL 通过环境变量接收 PostgreSQL 连接和连接池超时配置，不得把生产凭据写入仓库、日志或浏览器响应；缺少必需连接配置时必须拒绝启动。

#### Scenario: Database URL is missing

- **WHEN** Runtime 启动时没有提供 PostgreSQL 数据库连接串
- **THEN** 系统拒绝启动并指出缺少数据库配置，不回退到不可持久化的内存存储

#### Scenario: Database credentials are not exposed

- **WHEN** Runtime 输出启动、连接失败或 migration 失败信息
- **THEN** 日志和错误信息不包含数据库密码、完整连接串或模型凭据
