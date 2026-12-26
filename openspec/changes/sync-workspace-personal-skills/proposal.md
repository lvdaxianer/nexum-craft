# Proposal

## Why

项目工作区会话在创建或恢复 Runtime Session 时没有同步当前用户的个人 Skill，导致 251 环境的“我的 Skill”页面虽然有完整资源，工作区会话中的 `@` 建议却只能看到全局 Skill。快速会话已经具备个人 Skill 同步流程，因此需要补齐工作区会话的同等能力，避免不同会话入口产生不一致行为。

## What Changes

- 为项目工作区会话增加个人 Skill 同步接口和服务端对账流程。
- 使用个人 Skill 指纹和名称快照保证重复进入幂等，只在集合变化时更新 Runtime Session。
- 个人 Skill 变更时只删除上一轮由平台登记的个人来源，不影响项目模板 Skill 或其他 Session Skill。
- 工作区会话在个人 Skill 同步成功前不加载可交互聊天；失败时显示稳定错误并提供重试入口。
- 补充后端服务/接口测试、前端会话生命周期测试和工作区会话 API 文档。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 扩展个人 Session Skill 指纹同步，使项目工作区会话也必须在可用前完成个人 Skill 对账。

## Impact

- 后端：工作区 `SessionBinding` 领域、个人 Skill 同步服务、工作区会话 Controller，以及 Runtime Skill Gateway。
- 前端：`SessionWorkbenchPage` 的会话恢复、同步状态、失败重试和聊天挂载条件。
- API 文档：`apis/session.md` 增加工作区个人 Skill 同步端点。
- 依赖：不新增第三方依赖，复用已有个人 Skill 库、指纹服务、工作区物化器和 Nexum Runtime Session Skill API。
