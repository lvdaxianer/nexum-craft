# Proposal

## Why

项目创建后，用户无法在项目设置中追加或维护 Git 仓库，新增来源只能重新创建项目。现有服务端已经有多仓库配置和来源准备状态，但前端入口与会话内的 AI 增量同步没有闭环，导致配置和实际工作区脱节。

## What Changes

- 在项目管理抽屉增加 Git 仓库管理入口，支持新增、编辑用途/分支、移除关联和重复目录校验。
- 新增仓库后标记已有工作区为“待同步”，不自动改动已有工作区文件。
- 新工作区建立会话后自动发送平台生成的 AI Git 准备任务，已有工作区通过“让 AI 同步”发送增量任务。
- 为每个仓库持久化同步状态、失败错误码和可重试标志。成功仓库不重复执行，失败仓库可以单独重试。
- 让 AI 只能通过受控工作区工具执行 Clone/Checkout，任务中仅暴露来源、分支和相对目录，不暴露凭据或服务器绝对路径。
- 保留用户可观察的 AI 任务结果，区分成功、部分失败、凭据无权限、目标目录冲突和网络失败。

## Capabilities

### New Capabilities

- `platform/project-repository-management`: 项目创建后维护 Git 仓库配置，并向工作区提供待同步状态。

### Modified Capabilities

- `platform/project-multi-repository`: 允许项目创建完成后追加、替换和移除仓库配置，并保证已有工作区不被隐式覆盖。
- `platform/session-source-preparation`: 来源准备由会话中的受控 AI 工作区工具执行，支持新工作区全量任务和已有工作区增量任务。

## Impact

影响 Spring 项目管理 API、仓库配置服务、工作区会话桥接、Runtime 的工具注册/任务协议、项目管理前端抽屉和工作区状态缓存。复用已有用户级 Git 凭据与脱敏错误契约，新增接口文档维护在 `apis/project-management.md` 和 `apis/workspace-management.md`。
