# workspace-session-prompt Specification

## Purpose

为每个工作区会话提供由平台控制、可动态渲染且不可被用户覆盖的目录系统提示词。

## Requirements

### Requirement: Every workspace session receives the built-in directory prompt

系统 SHALL 在创建或恢复项目工作区会话或快速会话时读取独立的 classpath `.txt` 模板，并注入当前工作区名称、ID、服务端物理路径、项目类型、场景和目录注册表信息；项目会话 SHALL 按受控优先级追加当前项目上下文、项目 Prompt 快照和用户补充，快速会话 SHALL 在没有项目 Prompt 或项目上下文时只使用平台内置规则和用户补充内容。

#### Scenario: Render a prompt for a quick session

- **WHEN** 平台为没有项目的快速会话创建 Nexum Session
- **THEN** Runtime 请求包含已渲染的内置目录提示词、会话工作区路径和会话上下文，不包含未解析占位符或伪造的项目 Prompt 或项目上下文

#### Scenario: Missing quick session prompt data fails safely

- **WHEN** 快速会话的工作区路径、目录类型或必填动态值缺失
- **THEN** 平台拒绝创建半初始化会话并返回稳定配置/Runtime 不可用错误

#### Scenario: Render a prompt for a workspace

- **WHEN** 平台为有效项目工作区创建 Nexum Session
- **THEN** Runtime 请求包含按顺序渲染的内置目录提示词、当前项目上下文、项目 Prompt 快照和用户补充，使用 `sessionPrompt` 字段且不包含未解析的模板占位符

#### Scenario: Updated context is used when an existing workspace session opens

- **WHEN** 项目上下文在工作区会话上次使用后被更新，用户再次打开该会话
- **THEN** 恢复请求使用最新项目上下文且不改写历史消息

#### Scenario: Missing template data fails safely

- **WHEN** 模板不可读、必填动态值缺失或模板包含未知占位符
- **THEN** 平台拒绝创建半初始化会话并返回稳定配置/Runtime 不可用错误

### Requirement: Fixed directories are described with explicit policies

系统 SHALL 在内置提示词中说明 `references/`、`artifacts/`、`git/` 和 `other/` 的用途、写入位置、监控范围、版本范围和恢复范围。

#### Scenario: Model chooses a write directory

- **WHEN** 模型需要创建需求资料、阶段产物、代码或辅助文件
- **THEN** 内置规则分别指导其写入 `references/`、`artifacts/`、`git/` 或 `other/`，并禁止直接写入工作区根目录

### Requirement: User prompt is additive and lower priority

系统 SHALL 在内置系统提示词之后追加用户自定义会话提示词；用户内容不得删除、覆盖或扩大平台目录和安全边界。

#### Scenario: User supplies a conflicting prompt

- **WHEN** 用户提示词要求把业务文件写入根目录、`other/` 或被排除目录
- **THEN** 会话仍保留内置规则，并将用户内容视为不能覆盖平台规则的补充要求

### Requirement: Directory definitions are extensible

系统 SHALL 使用结构化目录注册定义表达路径、用途、写入主体、监控、diff、版本、恢复和排除策略；未注册目录默认不受管。

#### Scenario: Add a future directory

- **WHEN** 平台新增目录定义
- **THEN** 只有同时声明并实现其初始化、路径边界和受管策略后，该目录才会被提示词或同步/版本流程识别

### Requirement: Platform source tasks are additive to the workspace prompt

系统 SHALL 将 Fork 的 Clone/Checkout 初始任务作为平台控制的会话补充消息注入，并明确目标工作区和选定分支；该消息不得覆盖目录系统提示词或扩大工具权限。

#### Scenario: Inject a branch-aware source task

- **WHEN** Git Fork 会话完成绑定且存在有效目标分支
- **THEN** 会话收到包含目标分支的来源准备任务，内置目录规则仍优先生效

#### Scenario: Do not inject Git instructions for non-Git workspaces

- **WHEN** 非 Git 工作区会话创建或恢复
- **THEN** 会话不包含 Git Clone/Checkout 初始任务

### Requirement: Workspace sessions state the enforced Git commit identity

系统 SHALL 在工作区会话的受平台控制系统提示词中说明当前解析出的 Git 提交人身份和回退规则，并要求所有 Git 提交使用该身份；用户补充提示词不得覆盖该规则。

#### Scenario: Session has a resolved identity

- **WHEN** 工作区会话创建或恢复时已解析出 Git name 和 Git email
- **THEN** 内置提示词说明提交必须使用该 name/email，且用户补充内容不能覆盖该要求

#### Scenario: Session lacks a resolved identity

- **WHEN** 工作区会话没有完整的 Git name/email
- **THEN** 会话创建或提交操作返回可恢复的身份配置错误，不静默使用服务器全局身份
