# Proposal

## Why

`nexum-ai@1.1.2` 已在 ChatSurface 中提供 LLM/多模态模型选择 UI，但 Nexum bridge 只允许旧的单模型读取路径，导致模型池加载失败，输入栏退化为单个模型 chip。放行新版组件所需的只读模型目录路径，才能让现有依赖能力在工作区、快速会话和交付会话中真正可用。

## What Changes

- 在工作区、快速会话和交付会话的 Nexum bridge 中放行模型目录只读请求。
- 保持当前会话 ID、平台归属、权限策略和 Runtime 访问边界校验不变。
- 增加模型目录转发和非法路径拒绝的回归测试。
- 不在前端复制模型选择器；继续使用 `nexum-ai` 提供的 ChatSurface UI 和 Session 模型更新协议。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/nexum-runtime-bridge`: Chat Surface 的模型读取与 Session 模型选择请求必须通过受控 bridge 访问 Runtime；模型目录只读路径纳入允许范围。

## Impact

影响三个 Nexum bridge service 及其单元测试：工作区 Session、快速 Session、Delivery Session。无需升级 `nexum-ai`，无需新增公开平台 API；会话模型更新继续复用 Nexum Runtime 的现有 Session 模型接口和平台认证边界。
