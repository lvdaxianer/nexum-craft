# Proposal

## Why

个人 Skill 已经保存在 251 环境的个人库中，但会话进入或切换时仍可能使用旧的会话快照，用户也看不到当前会话是否已经同步。需要在不阻塞聊天恢复、也不自动发起同步的前提下，让会话明确展示版本差异，并由用户决定何时更新。

## What Changes

- 在快速会话和项目工作区会话进入、重新进入或切换目标时查询当前用户个人 Skill 版本。
- 将当前用户版本与会话最近成功同步版本进行比较；首次未同步或版本不一致时显示可操作的“立即同步”入口，版本一致时不显示提示。
- 保持会话历史、状态和聊天输入可用，版本查询失败或同步失败时显示可重试反馈，不自动调用同步接口。
- 用户点击同步后复用现有个人 Skill 同步接口；成功后更新会话版本、指纹和名称快照，并立即清除待同步提示。

## Capabilities

### New Capabilities

<!-- No new capability; the behavior belongs to the existing session/runtime bridge contracts. -->

### Modified Capabilities

- `platform/quick-session-mode`: 快速会话进入和切换改为版本检查加用户确认同步，不再自动同步。
- `platform/nexum-runtime-bridge`: 会话版本对账的入口改为前端展示差异和手动触发，成功同步后仍保存确认版本快照。

## Impact

- 前端：认证用户版本刷新、个人 Skill 状态、快速会话页、工作区会话页和会话列表状态。
- 后端 API：复用现有 `/auth/me` 版本查询和快速/工作区个人 Skill 同步接口，不新增外部路由。
- Runtime：不改变现有个人 Skill 替换协议，仅改变客户端触发时机。
- 测试与 OpenSpec：补充进入/切换查询、版本一致、未同步/不一致提示、手动成功和失败重试场景。
