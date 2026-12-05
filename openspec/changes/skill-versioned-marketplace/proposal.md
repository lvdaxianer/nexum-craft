# Proposal

## Why

Skill 会被复制到独立会话中，复制完成后应当成为不可变快照。当前上传同名 Skill 会覆盖原对象并复用逻辑资源版本，导致历史会话无法可靠追踪自己使用的包，也无法判断新版本是否可用。现在需要把 Skill 资源从“可覆盖文件”升级为“可审核、可切换的不可变版本集合”。

## What Changes

- 为同一个逻辑 Skill 保存多个不可变版本，每次成功上传生成递增版本号。
- 新上传版本独立保存 ZIP、SHA-256、描述和审核信息；上传不会覆盖已审核或已启用版本。
- 审核、版本历史、指定版本下载和当前版本切换都以版本为单位；只有审核通过版本才能成为当前版本。
- 当前 Skill 的启用/发布状态继续作用于当前版本；新版本审核期间不影响当前线上版本。
- 保留默认内容下载接口，默认下载当前版本；新增精确版本下载和版本列表能力。
- 现有 Skill 数据迁移为 v1，历史文件不删除；未来会话复制使用明确的版本号和 SHA 快照，本次不实现项目引用 UI。
- 上传继续只支持单个 ZIP，名称从 ZIP 文件名或唯一顶层目录推导，描述从 `SKILL.md` 提取，标签保持空数组。

## Capabilities

### New Capabilities

- `platform/skill-versioning`: 为 Skill 提供不可变版本、版本审核、当前版本切换和精确下载能力。

### Modified Capabilities

- `platform/skill-marketplace`: 将上传、审核、启停、发布、列表和删除行为从逻辑资源级调整为版本感知，同时保持两个审核 Tab 和单 ZIP 上传约束。

## Impact

- 后端：Skill 领域模型、仓储、服务、Controller、Flyway 迁移、对象存储 Key 和测试。
- 前端：Skill 类型、API、Pinia store、资源卡片、资源广场版本历史/切换交互和测试。
- 文档：Skill REST API 文档、OpenSpec 规格和实现计划。
- 数据：新增 Skill 版本表；既有 `skill_resources` 数据迁移为版本 1，旧对象保留。
