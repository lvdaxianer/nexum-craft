# platform/scenario-project-creation Specification

## Purpose

定义场景模板、CUSTOM 项目创建、Prompt/Skill 快照、会话注入及源资源变更隔离的完整边界。

## Requirements

### Requirement: Custom projects require a published prompt

系统 SHALL 只允许 CUSTOM 项目绑定一个已审核、已启用、已公开的 Prompt，可选绑定零个或多个同样可用的 Skill。

#### Scenario: Reject custom project without prompt

- **WHEN** 创建 CUSTOM 项目但未提供 Prompt
- **THEN** 系统返回 `400 PROJECT_PROMPT_REQUIRED`

#### Scenario: Clone immutable project snapshot

- **WHEN** 使用已发布模板或自定义 Prompt/Skill 创建项目
- **THEN** 系统在同一事务内保存 Prompt 正文、Prompt 版本和 Skill 版本/对象键快照

### Requirement: Existing project bindings never rebind

项目会话和后续工作区初始化 SHALL 只读取项目创建时绑定的场景模板版本快照；项目 SHALL 保存 `source_template_id` 与 `source_template_version`，源模板或源资源后续修改、发布、下架、停用或删除不会改变既有项目。

#### Scenario: Create project from published template version

- **WHEN** 使用已发布且已启用的场景模板创建项目
- **THEN** 系统在创建事务内记录模板版本，并复制该版本的 Prompt/Skill 快照到项目快照

#### Scenario: New template version does not rebind existing project

- **WHEN** 管理员发布同一模板的新版本
- **THEN** 已使用旧版本的项目继续读取旧快照，新项目才可选择新版本

#### Scenario: Deleted source preserves project behavior

- **WHEN** 管理员删除项目已使用的源模板
- **THEN** 项目仍使用项目快照正常初始化会话，且不依赖被删除的源模板记录

#### Scenario: Source template changes after project creation

- **WHEN** 管理员修改、发布或删除源模板及其资源
- **THEN** 已创建项目继续使用创建时的 Prompt 正文和 Skill 版本

### Requirement: Session prompt and skill provisioning are bounded

系统 SHALL 按内置目录规则、项目 Prompt 快照、用户补充的顺序拼装提示词，并把快照 Skill 安全解压到工作区 `.nexum/skills/` 内。

#### Scenario: Reject skill archive path traversal

- **WHEN** 快照 Skill 包含越过目标目录的 ZIP 条目
- **THEN** 系统返回 `SKILL_PROVISION_FAILED` 且不写出工作区边界
