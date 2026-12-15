# workspace-session-prompt Specification

## Purpose

为每个工作区会话提供由平台控制、可动态渲染且不可被用户覆盖的目录系统提示词。

## Requirements

### Requirement: Every workspace session receives the built-in directory prompt

系统 SHALL 在创建或恢复项目工作区会话或快速会话时读取独立的 classpath `.txt` 模板，并注入当前工作区名称、ID、服务端物理路径、项目类型、场景和目录注册表信息；项目会话 SHALL 追加项目 Prompt 快照，快速会话 SHALL 在没有项目 Prompt 时只使用平台内置规则和用户补充内容。

#### Scenario: Render a prompt for a quick session

- **WHEN** 平台为没有项目的快速会话创建 Nexum Session
- **THEN** Runtime 请求包含已渲染的内置目录提示词、会话工作区路径和会话上下文，不包含未解析占位符或伪造的项目 Prompt

#### Scenario: Missing quick session prompt data fails safely

- **WHEN** 快速会话的工作区路径、目录类型或必填动态值缺失
- **THEN** 平台拒绝创建半初始化会话并返回稳定配置/Runtime 不可用错误

#### Scenario: Render a prompt for a workspace

- **WHEN** 平台为有效项目工作区创建 Nexum Session
- **THEN** Runtime 请求包含已渲染的内置目录提示词和按顺序追加的项目 Prompt/用户补充，使用 `sessionPrompt` 字段且不包含未解析的模板占位符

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
