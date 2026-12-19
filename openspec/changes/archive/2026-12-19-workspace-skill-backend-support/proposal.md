# Proposal

## Why

前端已经完成多 Skill 上传、整个工作区 Monaco 编辑器和文件删除交互，但当前后端仍只支持单个 Skill 结果，Coding 接口也缺少前端调用的二进制标识和删除路由。现在需要补齐后端契约，确保前端操作真实落盘、受权限和路径边界保护，并保持已有 Skill 版本与资料上传规则。

## What Changes

- 支持一个 ZIP 中包含多个顶层 Skill 目录，例如 `A/`、`B/`、`C/`，每个目录生成独立 Skill 资源和独立 ZIP 内容。
- `POST /api/v1/skills` 返回批量资源结构 `{ skills: [...] }`，单 Skill 上传也使用同一结构；非法批次不得留下部分资源。
- 保留扁平 ZIP、单顶层目录 ZIP、ZIP 大小/解压大小/条目数限制和路径安全校验。
- 工作区资料后端继续将任意文件写入 `references/raw/`，不增加文件扩展名限制，不提供需求文档转换入口。
- Coding 文件列表返回 `binary` 标识并过滤仓库隐藏 `.git/` 元数据，同时保留工作区普通 `git/` 目录。
- 新增 `DELETE /api/v1/workspaces/{id}/files/{fileId}`，支持删除工作区内文件或目录，目录递归删除且不能删除工作区根目录。
- 保存、删除和批量 Skill 上传继续执行工作区/平台权限、路径边界、审计、同步和稳定错误处理。

## Capabilities

### New Capabilities

无。本次变更扩展现有 Skill、工作区资料和 Coding 工作台能力，不引入新的独立业务能力。

### Modified Capabilities

- `platform/skill-marketplace`: 将合法 ZIP 从单 Skill 布局扩展为支持多个顶层 Skill 目录，并将上传响应改为批量资源结果。
- `platform/workspace-material-upload`: 明确资料文件类型不受扩展名限制，同时保持 `references/raw/` 固定边界和可重试上传语义。
- `workbench-real-api`: 扩展真实 Coding 文件接口，返回二进制标识，隐藏 `.git/` 元数据，并支持安全递归删除工作区文件和目录。

## Impact

- Backend Skill validator/service/controller、Skill 上传契约测试和 Skill API 文档。
- Backend workspace Coding service/controller、文件 DTO、路径安全、同步/审计和 Controller 契约测试。
- Workspace material service/controller 的服务端文件类型校验和测试。
- `apis/skill-marketplace.md`、`apis/workbench-management.md` 以及受影响的工作区 API 文档。
- 不新增数据库迁移；复用现有 Skill 资源/版本模型、文件存储、工作区根目录、同步 outbox 和审计服务。
