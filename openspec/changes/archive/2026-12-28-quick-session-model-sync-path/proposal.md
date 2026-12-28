# Proposal

## Why

已有快速会话在发送新 prompt 前同步当前模型凭据时，会错误地把历史工作区路径当作本次模型同步的文件访问目标进行平台根目录校验。平台根目录变更或旧会话使用历史根目录后，模型同步被拒绝，导致原本仍可用的会话无法继续发送消息。

## What Changes

- 让快速会话的模型凭据同步只校验会话归属和模型配置，不把历史工作区路径作为模型同步的文件操作路径。
- 保留 Fork、会话清理、个人 Skill 同步等实际访问文件的路径边界校验。
- 增加回归测试，覆盖历史会话路径位于当前平台根目录之外时仍可同步模型配置。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/quick-session-mode`：继续快速会话时，模型凭据轮换同步不得因与当前根目录不一致的历史路径误拒绝原会话；原会话、Runtime Session 和历史消息保持不变。

## Impact

- 影响后端快速会话 Runtime provisioner 及其单元测试。
- 不改变数据库结构、HTTP 路由、Runtime 模型同步协议或实际文件操作的安全边界。
- 不新增依赖和配置项。
