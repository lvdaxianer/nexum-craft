# Spec Delta

## MODIFIED Requirements

### Requirement: Every workspace session receives the built-in directory prompt

系统 SHALL 在创建或恢复项目工作区会话或快速会话时读取独立的 classpath `.txt` 模板，并注入当前工作区名称、ID、服务端物理路径、项目类型、场景和目录注册表信息；项目会话 SHALL 按受控优先级追加当前项目上下文、项目 Prompt 快照和用户补充，快速会话 SHALL 在没有项目 Prompt 或项目上下文时只使用平台内置规则和用户补充内容。

#### Scenario: Render a prompt for a quick session

- **WHEN** 平台为没有项目的快速会话创建 Nexum Session
- **THEN** Runtime 请求包含已渲染的内置目录提示词、会话工作区路径和会话上下文，不包含未解析占位符或伪造的项目 Prompt 或项目上下文

#### Scenario: Missing quick session prompt data fails safely

- **WHEN** 快速会话的工作区路径、目录类型或必填动态值缺失
- **THEN** 平台拒绝创建半初始化会话并返回稳定配置/Runtime 不可用错误

#### Scenario: Render a prompt for a workspace

- **WHEN** 平台为有效项目工作区创建或恢复 Nexum Session
- **THEN** Runtime 请求包含按顺序渲染的内置目录提示词、当前项目上下文、项目 Prompt 快照和用户补充，使用 `sessionPrompt` 字段且不包含未解析的模板占位符

#### Scenario: Updated context is used when an existing workspace session opens

- **WHEN** 项目上下文在工作区会话上次使用后被更新，用户再次打开该会话
- **THEN** 恢复请求使用最新项目上下文且不改写历史消息

#### Scenario: Missing template data fails safely

- **WHEN** 模板不可读、必填动态值缺失或模板包含未知占位符
- **THEN** 平台拒绝创建半初始化会话并返回稳定配置/Runtime 不可用错误
