# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime session creation carries platform workspace instructions

系统 SHALL 在服务端创建或恢复 Session 时，将渲染后的工作区内置系统提示词和项目快照 Prompt 以 Runtime 支持的 Session Prompt 字段传给 Runtime，并保留平台上下文和服务端工作区目录；浏览器不得直接决定系统提示词或物理路径。新建 Session 的请求 SHALL 强制携带 `goalMode: true`，客户端传入的 `goalMode: false` 不得关闭该模式。

#### Scenario: Create a session with built-in workspace instructions

- **WHEN** 平台为工作区创建 Nexum Session
- **THEN** Runtime 请求包含按平台规则渲染的内置目录提示词、项目模板 Prompt 追加内容、服务端生成的工作区目录和平台上下文，且使用 `sessionPrompt` 字段

#### Scenario: User prompt cannot replace platform rules

- **WHEN** 用户提供自定义会话提示词
- **THEN** Runtime 收到的组合提示词仍以平台内置规则和项目 Prompt 为优先，用户内容只能作为追加要求

#### Scenario: Every new session starts in Goal Mode

- **WHEN** 平台通过任意受控会话创建入口创建 Nexum Session，客户端未提供或提供 `goalMode: false`
- **THEN** 下游 Runtime 请求包含 `goalMode: true`，且客户端不能关闭该模式
