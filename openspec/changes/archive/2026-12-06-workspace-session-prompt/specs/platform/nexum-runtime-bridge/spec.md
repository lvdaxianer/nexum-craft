# Delta for platform/nexum-runtime-bridge

## ADDED Requirements

### Requirement: Runtime session creation carries platform workspace instructions

系统 SHALL 在服务端创建或恢复 Session 时，将渲染后的工作区内置系统提示词传给 Runtime，并保留平台上下文和服务端工作区目录；浏览器不得直接决定系统提示词或物理路径。

#### Scenario: Create a session with built-in workspace instructions

- **WHEN** 平台为工作区创建 Nexum Session
- **THEN** Runtime 请求包含内置目录系统提示词和服务端生成的工作区上下文

#### Scenario: User prompt cannot replace platform rules

- **WHEN** 用户提供自定义会话提示词
- **THEN** Runtime 收到的组合提示词仍以平台内置规则为优先，用户内容只能作为追加要求
