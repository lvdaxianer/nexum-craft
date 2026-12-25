# platform/scenario-project-creation Specification

## Purpose

定义场景模板、CUSTOM 项目创建、Prompt/Skill 快照、会话注入及源资源变更隔离的完整边界。

## Requirements

### Requirement: Custom projects require a published prompt

系统 SHALL 允许 CUSTOM 项目绑定零个或一个已审核、已启用、已公开的 Prompt，并允许绑定零个或多个同样可用的 Skill。选择场景模板时，模板 SHALL 自带有效 Prompt；不使用场景模板的自定义组合可以不提供 Prompt。

#### Scenario: Create custom project without a prompt

- **WHEN** 用户创建 CUSTOM 项目，未选择场景模板、未提供 Prompt，并提供合法的项目来源（包括 Git 仓库）
- **THEN** 系统创建项目并继续完成工作区和会话初始化，不返回 `PROJECT_PROMPT_REQUIRED`

#### Scenario: Create custom project with skills but without a prompt

- **WHEN** 用户创建 CUSTOM 项目，未选择场景模板、未提供 Prompt，但选择一个或多个可用 Skill
- **THEN** 系统保存 Skill 版本快照并将其绑定到当前 Session，项目仍然创建成功

#### Scenario: Reject unavailable custom prompt

- **WHEN** 用户为未选择场景模板的 CUSTOM 项目提供未审核、未启用、未公开或不存在的 Prompt
- **THEN** 系统返回 `400 PROJECT_PROMPT_REQUIRED`

#### Scenario: Template mode keeps its prompt requirement

- **WHEN** 用户选择场景模板模式但未选择有效的已发布模板
- **THEN** 系统拒绝创建；选择有效模板时，系统使用该模板版本自带的 Prompt 快照

#### Scenario: Clone immutable project snapshot

- **WHEN** 使用已发布模板或自定义 Prompt/Skill（包括仅 Skill）创建项目
- **THEN** 系统在同一事务内保存存在的 Prompt 正文与版本，以及所选 Skill 的版本和对象键快照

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

系统 SHALL 按内置目录规则、可选的项目 Prompt 快照、用户补充的顺序拼装提示词，并把快照 Skill 安全解压到工作区 `.nexum/skills/` 内；创建或恢复会话时 SHALL 将存在的项目 Prompt 作为 Session Prompt 注入，并将每个快照 Skill 作为私有 Skill 添加并启用到该会话，不得注册为 Runtime Global Skill。

#### Scenario: Create a promptless custom session

- **WHEN** 用户使用不含项目 Prompt 的 CUSTOM 项目创建或恢复会话
- **THEN** Runtime 只收到平台内置工作区规则和用户本次补充内容，不追加空的项目 Prompt 片段，并且会话创建成功

#### Scenario: Create a skill-only custom session

- **WHEN** 用户使用不含项目 Prompt 但包含一个或多个 Skill 快照的 CUSTOM 项目创建会话
- **THEN** Runtime 收到平台内置工作区规则，工作区包含安全解压的 Skill，且每个 Skill 只绑定并启用在当前 Session 中

#### Scenario: Create a template-backed session
- **WHEN** 使用包含 Prompt 和一个或多个 Skill 的已发布场景模板创建项目
- **THEN** 系统使用项目快照创建会话，Runtime 收到组合后的 Session Prompt，工作区包含安全解压的 Skill，且每个 Skill 只绑定并启用在当前 Session 中，不新增 Global Registry 注册

#### Scenario: Restore a template-backed session
- **WHEN** 用户首次进入或重试创建一个已有项目工作区但尚未完成会话绑定的项目
- **THEN** 系统只读取项目创建时的 Prompt/Skill 快照，补齐文件和当前 Session 私有 Skill 绑定，不重新读取源模板当前内容

#### Scenario: Provisioning is idempotent across retries
- **WHEN** 同一项目会话初始化请求因 Runtime 或网络失败后重复执行
- **THEN** 系统不得创建重复的 Global Skill 注册或 Session 私有绑定，成功重试后项目进入可用状态，失败时保留可诊断且可重试的状态

#### Scenario: Template has no skills
- **WHEN** 场景模板只包含 Prompt 而不包含 Skill
- **THEN** 系统仍注入 Session Prompt 并创建会话，不调用任何 Skill 注册或绑定接口

#### Scenario: Reject skill archive path traversal

- **WHEN** 快照 Skill 包含越过目标目录的 ZIP 条目
- **THEN** 系统返回 `SKILL_PROVISION_FAILED` 且不写出工作区边界

### Requirement: Project creation applies an initial branch only to Git sources

系统 SHALL 允许 Git 项目为每条 Git 仓库指定首个工作区的初始分支；普通文件夹、空白探索和问答项目 SHALL 不展示、不提交且不应用 Git 分支。历史单仓库项目 SHALL 继续兼容旧 `source` 与 `branch` 字段。

#### Scenario: Create a Git project with multiple initial branches

- **WHEN** 用户为前端仓库填写 `main`、为后端仓库填写 `develop`
- **THEN** 初始化请求分别携带两个仓库的分支，工作区为每个仓库生成独立准备任务

#### Scenario: Create a Git project with an initial branch

- **WHEN** 用户创建 Git 项目并填写 `develop` 作为初始分支
- **THEN** 初始化请求携带该分支，首个工作区记录 `develop`

#### Scenario: Create a non-Git project without a branch

- **WHEN** 用户创建普通文件夹、空白探索或问答项目
- **THEN** 创建界面不显示初始分支，服务端忽略任何客户端伪造的分支值并记录“无 Git 分支”

#### Scenario: Preserve legacy source and branch

- **WHEN** 历史项目只保存单一 `source` 和 `branch`
- **THEN** 创建后的会话继续使用该来源和分支，不要求用户迁移后才能进入工作区

### Requirement: Project creation exposes usable capabilities to ordinary users

系统 SHALL 向已认证普通用户返回当前平台内已审核、已启用、已公开且未删除的模板、Prompt 和 Skill 选项；资源发布、编辑、下线和删除仍 SHALL 需要管理员权限。

#### Scenario: Ordinary user selects a published capability

- **WHEN** 普通用户打开项目创建页
- **THEN** 可选择可用的已发布资源，查询不返回无权限错误，也不展示未发布资源

#### Scenario: Ordinary user cannot manage capabilities

- **WHEN** 普通用户调用资源发布、编辑、下线或删除接口
- **THEN** 服务端返回 `403` 且不改变资源状态
