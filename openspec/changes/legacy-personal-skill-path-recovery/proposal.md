# Proposal

## Why

旧快速会话可能保留历史 `_pending/...` 工作区路径，但实际受控会话目录已经按 workspace ID 创建。个人 Skill 手动同步目前直接拒绝这类记录，导致用户即使点击重试也持续收到 `PATH_OUT_OF_BOUND`。

本次修复现在进行，是因为版本校验入口已经上线，旧会话路径问题会直接阻断个人 Skill 的正常更新。

## What Changes

- 个人 Skill 同步在发现旧 `_pending/...` 路径时，按服务端 workspace ID 解析受控 `_sessions/<workspaceId>` 目录。
- 仅当受控目录真实存在且不是符号链接时才恢复；不存在或不受管的路径继续返回稳定的路径边界错误。
- 增加回归测试，覆盖旧路径可恢复和恢复目标不存在时拒绝两种场景。
- 不修改客户端错误展示、不直接改写数据库路径、不移动用户工作区文件。

## Capabilities

### New Capabilities

<!-- None. -->

### Modified Capabilities

- `platform/quick-session-mode`: 旧快速会话的受控工作区路径可恢复时，个人 Skill 同步不得因遗留 `_pending` 记录而失败。

## Impact

- 后端：`PersonalSkillSessionSyncService` 及其单元测试。
- API：保持现有个人 Skill 同步接口、错误码和响应结构不变。
- 存储：只读取受控目录并物化 Skill，不新增数据库迁移或外部依赖。
