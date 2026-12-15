# Proposal

## Why

快速会话创建成功后，聊天请求把平台会话 ID 原样放入 Runtime 路径；桥接层实际校验的是 Runtime Session ID，因此首条 prompt、历史和事件请求会被错误拒绝。现在需要修复这条核心链路，否则会话模式只能创建，无法真正聊天。

## What Changes

- 在快速会话 Nexum 桥接层中，将平台会话 ID 下的内部请求安全转换为对应 Runtime Session ID 后再转发。
- 同步处理 prompt、历史消息、事件流和权限策略请求中的会话标识。
- 保留归档只读、路径白名单和用户归属校验，平台 ID 不匹配时继续拒绝请求。
- 增加桥接层回归测试，覆盖平台 ID 转发成功、权限查询转换和越权标识拒绝。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/quick-session-mode`: 修复快速会话创建后聊天桥接必须可用，并保持会话标识隔离校验。

## Impact

- 后端：`ConversationSessionNexumBridgeService` 及其单元测试。
- 对外 API：不改变快速会话 REST 响应结构；仅修正 `/api/v1/sessions/{id}/nexum/**` 的内部转发行为。
- 前端：无需改动，继续使用平台会话 ID 作为页面和桥接入口标识。
- Runtime：收到的内部路径和权限查询将使用真实 Runtime Session ID。
