# Proposal

## Why

工作区绑定保存的 Runtime Session 只在创建时写入平台数据库，但本地 Runtime 可以被启动到另一套 PostgreSQL 数据库；此时平台仍持有旧 Session ID，Runtime 返回 `NEXUM_SESSION_NOT_FOUND`，页面只能显示笼统的“Runtime 暂不可用”。这会让重启后的会话无法恢复，也无法快速判断是服务不可达还是持久化边界错配。

## What Changes

- 统一本地开发启动链路，使 Spring 平台与 Nexum Runtime 显式复用同一个 Runtime PostgreSQL 数据库、端口和认证令牌。
- 为 Runtime 启动增加持久化边界自检，避免在未明确配置时静默使用另一套本地数据库。
- 为平台桥接补充 Runtime Session 不存在时的稳定、可诊断错误语义，并保留前端重试恢复路径。
- 增加回归测试和本地联调检查，覆盖重启后原 Session 可读取、数据库错配可被识别、普通 Runtime 不可达仍返回稳定错误。

## Capabilities

### New Capabilities

- `platform/runtime-persistence-alignment`: 平台与 Runtime 使用一致的持久化边界，并在启动或桥接时识别错配。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: Runtime Session 不存在时的桥接错误需要可诊断且可重试；已有会话恢复不得因错误数据库配置而伪造成功。

## Impact

- 影响 `nexum-runtime` 启动配置/自检、Spring Session bridge 错误映射、本地启动文档或脚本。
- 不改变浏览器 Chat Protocol URL、平台权限边界、Session ID 或业务数据模型。
- 不删除或重建现有 Runtime Session；修复以持久化边界一致和安全恢复为前提。
