# Proposal

## Why

生产环境当前会在缺少管理员用户名或密码时静默跳过管理员预置，导致组织、角色和权限已经存在，但用户表为空，应用启动后无法登录。需要把管理员凭据变成生产启动契约，让部署错误在启动阶段暴露，并让现有幂等预置逻辑真正完成首个管理员创建。

## What Changes

- 生产环境默认使用 `admin` 作为管理员用户名，仍要求密码通过环境变量或密钥注入。
- 生产环境缺少管理员用户名或密码时启动失败，并给出配置变量提示。
- 保留管理员创建、角色权限补齐、已有账号密码同步和重复启动幂等行为。
- 增加生产配置、缺失配置和重复预置测试，并补充部署配置说明。

## Capabilities

### New Capabilities

<!-- No new capability; this change updates the existing bootstrap contract. -->

### Modified Capabilities

- `organization/bootstrap-data`: 生产环境必须在启动时完成可登录管理员预置，缺少凭据时不得静默启动。

## Impact

- 影响认证配置、管理员预置服务及其测试。
- 影响生产部署：必须提供 `NEXUM_AUTH_ADMIN_PASSWORD`；可选使用 `NEXUM_AUTH_ADMIN_USERNAME` 覆盖 `admin`。
- 不新增外部依赖、数据库表或公开 API。
