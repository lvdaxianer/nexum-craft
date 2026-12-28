# Proposal

## Why

快速会话页面点击切换后，URL 和标题会更新，但 Teleport 挂载的聊天实例可能被移除，页面只能通过刷新恢复。现有单元测试未覆盖平台布局、路由页面和共享运行时的真实组合，导致切换竞态未被发现。

## What Changes

- 保持快速会话聊天挂载槽在切换期间稳定存在。
- 使用局部加载/错误遮罩表达切换状态，不因等待新目标而销毁聊天挂载点。
- 新目标成功解析后才替换前台 Chat Surface；失败时保留上下文并提供重试。
- 增加真实布局组合测试，验证连续切换、重选当前会话和失败恢复。

## Capabilities

### New Capabilities

<!-- None. This change strengthens an existing runtime-switching contract. -->

### Modified Capabilities

- `platform/session-runtime-switching`: 切换期间必须保留稳定挂载点，并保证新目标最终拥有唯一前台聊天实例。

## Impact

- 影响 `SessionChatPane`、共享 `SessionRuntimeHost` 的挂载生命周期及其前端测试。
- 不修改后端 API、认证协议、模型配置或运行时任务取消语义。
