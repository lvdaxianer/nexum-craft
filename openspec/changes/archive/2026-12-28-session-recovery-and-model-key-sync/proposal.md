# Proposal

## Why

快速会话列表点击已有会话时，URL 和选中样式会更新，但聊天运行时的首次加载若卡住，重复点击同一行不会再次触发恢复，右侧因此停留在空白或加载状态。与此同时，平台更新模型 Key 后，已有 Runtime Session 不会自动同步新凭据，导致历史可以读取但继续执行仍可能使用旧 Key。

## What Changes

- 让重复选择当前快速会话显式触发一次可取消、可重试的聊天恢复流程。
- 为会话恢复提供明确的加载、失败和重试状态，避免恢复失败后留下无操作的空白区域。
- 在已有快速会话继续执行 prompt 前，服务端重新读取当前平台模型配置并同步 Runtime 模型凭据，不向浏览器暴露 Key。
- 保持原平台会话、Runtime Session、历史消息和工作区不变，不通过删除重建来规避旧凭据。
- 增加重复点击、恢复失败重试和模型凭据更新后的旧会话续用测试。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/quick-session-mode`: 重新进入活动快速会话必须可恢复、可重试，并使用当前平台模型配置继续执行。
- `platform/session-runtime-switching`: 同一目标重复选择必须重新触发恢复；恢复失败不得把聊天区域永久留在无操作状态。
- `platform/nexum-runtime-bridge`: 已有会话重新进入时，Runtime 模型配置必须与当前平台配置同步且保留原会话标识。

## Impact

- 前端：快速会话模式页、聊天面板及相关单元测试。
- 后端：快速会话 Runtime provisioner、Nexum Runtime gateway 及相关服务测试。
- Runtime：通过现有受控模型同步接口更新当前模型配置；不新增浏览器直连和不改变历史协议。
- 数据与安全：不修改会话数据表，不记录或返回模型 Key 原文；保留现有平台与会话授权边界。
