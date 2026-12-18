# Proposal

## Why

归档会话当前可以进入归档列表，但恢复入口不稳定且没有完整的永久删除路径；项目创建也只能绑定一个 Git 来源，无法覆盖前后端分仓库或多个并行仓库的实际项目结构。工作区资料入口目前只保存浏览器端占位信息，终端上传又可以绕过资料目录边界，导致用户无法可靠管理项目输入资料。

现在统一补齐会话、项目来源和工作区资料的生命周期，避免继续在单仓库和临时上传模型上叠加功能。

## What Changes

- 修复归档会话列表中的直接恢复流程，成功后回到活动会话列表并保持当前选择状态。
- 为归档会话增加经过确认的永久删除，删除平台记录、Runtime 会话、工作区目录和快照；物理清理失败时保留可重试状态。
- 将项目单一 Git 来源扩展为多个仓库配置，按远程仓库名自动克隆到 `git/<repo-name>`，每个仓库独立记录分支和准备状态。
- 支持多仓库准备的部分成功和按失败仓库重试，不重新处理已成功仓库。
- 允许普通用户选择已审核、已启用、已公开的模板、Prompt 和 Skill；发布、编辑、下线和删除仍只对管理员开放。
- 将工作区资料上传改为真实的多文件上传，统一写入 `references/raw/` 并接入同步/版本管理。
- **BREAKING** 移除终端上传按钮、拖拽上传以及终端上传 API，避免资料写入绕过工作区资料边界。
- 保留已有单仓库项目和历史工作区的读取兼容性。

## Capabilities

### New Capabilities

- `platform/project-multi-repository`: 项目绑定多个 Git 仓库、自动目录映射和独立准备状态。
- `platform/workspace-material-upload`: 工作区资料上传、边界校验、同步和失败重试。

### Modified Capabilities

- `platform/quick-session-mode`: 增加归档会话永久删除和磁盘清理恢复语义。
- `platform/scenario-project-creation`: 项目创建从单一来源扩展为多仓库配置，并保持可用资源权限边界。
- `platform/session-source-preparation`: 初始来源准备任务支持多个仓库、独立目录和部分失败重试。
- `platform/prompt-marketplace`: 普通用户可读取已发布可用 Prompt 选项，管理写操作仍受权限控制。
- `platform/skill-marketplace`: 普通用户可读取已发布可用 Skill 选项，管理写操作仍受权限控制。
- `workspace-resource-management`: 工作区资料目录承担正式上传，移除终端任意目录上传入口。
- `platform/workspace-recovery`: 新上传资料继续纳入 `references` 的异步持久化和恢复范围。

## Impact

- 前端：会话归档页面、会话列表、项目创建页、工作区抽屉、终端组件、项目和工作区 API/store/mock/tests。
- 后端：会话 Controller/Service/Repository、项目请求/持久化/Provisioning、工作区上传与路径边界、模板/Prompt/Skill 选项查询、数据库迁移和 API 文档。
- 数据：新增多仓库配置和独立准备状态；历史单仓库 `source` 数据需要兼容读取或迁移。
- Runtime/文件系统：永久删除需要清理 Runtime 会话及平台根目录内的工作区和快照；资料上传必须走安全的 `references/raw/` 边界。
- 对外契约：新增会话永久删除和正式资料上传接口；终端上传接口移除，属于破坏性 API 变更。
