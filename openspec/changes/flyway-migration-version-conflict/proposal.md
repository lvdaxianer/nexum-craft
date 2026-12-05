# Proposal

## Why

后端当前存在两个同名的 Flyway V14 迁移，导致应用启动时 Flyway 拒绝加载迁移目录，前后端服务无法正常联调。数据库历史已将工作区持久化记录为 V13，因此需要恢复源码迁移版本与已应用历史一致。

## What Changes

- 将工作区持久化迁移从 V14 恢复为 V13，保留 SQL 内容不变。
- 保留 Skill 广场迁移为 V14，消除迁移版本冲突。
- 增加迁移版本契约测试，防止重复版本和已应用版本漂移再次进入代码库。

## Capabilities

### New Capabilities

无。该变更修复已有数据库启动行为，不引入新的业务能力。

### Modified Capabilities

无。该变更不改变业务需求或 API 契约。

## Impact

- Backend Flyway migration resource filenames.
- Backend migration-focused test coverage.
- Application startup and local PostgreSQL integration verification.
