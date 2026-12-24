# Proposal

## Why

物理机部署后点击“新会话”会等待约 30 秒并提示“请求超时”。Backend 已写入会话后才等待 Runtime 激活 `token-usage` 插件；该平台内置插件未被标记为自动插件，Runtime 因等待权限回复而阻塞。

## What Changes

- 将平台自带的 `token-usage` 插件加入 Runtime 自动激活列表。
- 在物理机部署手册中记录插件文件、Usage Sink 环境变量和 systemd 重启顺序要求。
- 保持用户自定义插件仍遵循现有权限策略。

## Capabilities

### New Capabilities

无。该变更修复已有会话创建链路，不引入新的业务能力。

### Modified Capabilities

无。该变更不改变 API 契约。

## Impact

- `nexum-runtime` 会话创建时的插件激活策略和测试。
- 物理机部署手册及运行时发布物完整性检查。
