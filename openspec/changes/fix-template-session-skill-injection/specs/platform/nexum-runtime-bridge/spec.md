# Spec Delta

## MODIFIED Requirements

### Requirement: Runtime session creation carries platform workspace instructions

系统 SHALL 在服务端创建或恢复 Session 时，将渲染后的工作区内置系统提示词和项目快照 Prompt 以 Runtime 支持的 Session Prompt 字段传给 Runtime，并保留平台上下文和服务端工作区目录；浏览器不得直接决定系统提示词或物理路径。

#### Scenario: Create a session with built-in workspace instructions

- **WHEN** 平台为工作区创建 Nexum Session
- **THEN** Runtime 请求包含按平台规则渲染的内置目录提示词、项目模板 Prompt 追加内容、服务端生成的工作区目录和平台上下文，且使用 `sessionPrompt` 字段

#### Scenario: User prompt cannot replace platform rules

- **WHEN** 用户提供自定义会话提示词
- **THEN** Runtime 收到的组合提示词仍以平台内置规则和项目 Prompt 为优先，用户内容只能作为追加要求

## ADDED Requirements

### Requirement: Template skills are registered and enabled for the session

系统 SHALL 在会话可用前，将已安全解压的模板 Skill 目录注册到 Runtime，并将注册成功的 Skill 绑定且启用到目标 Session；重复执行 SHALL 按 Skill 目录和 Session 幂等处理。

#### Scenario: Register and enable a template skill

- **WHEN** 项目快照包含一个有效 Skill 包且目标 Session 创建成功
- **THEN** Runtime Skill Registry 返回可用 Skill，目标 Session 的 Skill 列表包含该 Skill 且状态为启用

#### Scenario: Runtime registration fails

- **WHEN** Skill 目录无效、注册接口失败或会话启用接口失败
- **THEN** 平台不将项目标记为成功初始化，返回稳定的 Runtime/Skill 失败结果，并允许后续重试补齐缺失步骤

#### Scenario: Reconcile an already registered skill

- **WHEN** 同一项目的重试请求再次处理已注册 Skill 或已有会话绑定
- **THEN** 系统复用现有注册和绑定，不产生重复资源，并最终确保 Skill 对当前 Session 处于启用状态
