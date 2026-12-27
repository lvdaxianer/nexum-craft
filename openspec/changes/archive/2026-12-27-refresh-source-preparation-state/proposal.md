# Proposal

## Why

来源准备任务完成后，工作区中的代码已经真实落地，但用户刷新会话页时，前端会再次使用服务端遗留的 `PROCESSING` 状态初始化本地状态，导致已完成的仓库重新显示“AI 处理中”。这会误导用户并可能让用户重复执行 Clone。

## What Changes

- 刷新或恢复会话时，以当前工作区真实文件树中的 `git/<repo-name>` 目录作为已完成来源的事实依据。
- 防止旧的服务端 `PENDING`/`PROCESSING` 状态覆盖已经落地的仓库状态。
- 全部仓库已完成时继续隐藏来源准备提示；未完成或失败仓库仍保留原有重试路径。
- 增加回归测试，覆盖完成后刷新、部分仓库完成和未完成仓库继续处理的场景。

## Capabilities

### New Capabilities

<!-- 无新增能力。 -->

### Modified Capabilities

- `platform/session-source-preparation`: 会话刷新时必须恢复真实的来源准备完成状态，不重复展示或发送已完成仓库任务。

## Impact

- 前端：`frontend/src/modules/session/source-preparation.ts`、`SessionWorkbenchPage.vue` 及其测试。
- OpenSpec：修改会话来源准备能力的刷新/恢复语义。
- 后端 API、数据库结构和 Runtime 协议保持不变。
