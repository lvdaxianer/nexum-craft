# Delta for platform/scenario-project-creation

## MODIFIED Requirements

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
