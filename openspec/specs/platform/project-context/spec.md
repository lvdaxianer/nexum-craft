# platform/project-context Specification

## Purpose

为项目提供可选、可持续维护且按项目隔离的上下文，使新建和恢复会话都能稳定获得同一份项目背景与约束，而不要求用户重复输入。

## Requirements

### Requirement: Projects can store optional context

系统 SHALL 为项目持久化一段可选的上下文文本；上下文为空或仅包含空白时，系统 SHALL 将其视为空上下文而不是生成额外提示词。

#### Scenario: Create a project without context

- **WHEN** 用户创建项目时不填写项目上下文
- **THEN** 项目创建成功，返回空上下文，创建项目会话时不追加项目上下文

#### Scenario: Create a project with context

- **WHEN** 用户创建项目时提交合法的项目上下文
- **THEN** 项目成功保存上下文，后续项目查询返回该上下文

#### Scenario: Reject an oversized context

- **WHEN** 用户提交超过服务端项目上下文上限的文本
- **THEN** 服务端返回稳定的校验错误，项目原有上下文和其它字段保持不变

### Requirement: Active project context can be edited

系统 SHALL 允许用户在未归档项目设置中修改项目上下文，并 SHALL 复用项目资料更新的权限、失败恢复和状态同步边界。

#### Scenario: Update project context

- **WHEN** 用户提交未归档项目的合法新上下文
- **THEN** 服务端保存新上下文并返回最新项目资料，项目设置和已加载项目视图同步更新

#### Scenario: Archived project context is read-only

- **WHEN** 用户打开已归档项目的设置
- **THEN** 上下文只读且不提供保存入口，项目上下文保持不变

#### Scenario: Failed context update preserves input

- **WHEN** 上下文更新请求失败
- **THEN** 编辑界面停止加载、保留用户输入并显示可重试的错误反馈

### Requirement: Project sessions carry the current context on create and open

系统 SHALL 在创建或打开项目工作区会话时读取当前项目上下文；非空上下文 SHALL 作为一次项目级补充提示词携带，空上下文 SHALL 不产生空提示词或占位文本。

#### Scenario: New session receives project context

- **WHEN** 用户为配置了项目上下文的工作区创建会话
- **THEN** Runtime 收到包含当前项目上下文的受控会话提示词

#### Scenario: Existing session receives updated context when opened

- **WHEN** 用户修改项目上下文后重新打开已有工作区会话
- **THEN** 会话恢复流程使用最新项目上下文，历史消息内容不被改写

#### Scenario: Empty context is omitted

- **WHEN** 用户打开没有项目上下文的工作区会话
- **THEN** Runtime 请求不包含空的项目上下文段落、`null` 文本或未解析占位符

### Requirement: Project context cannot override platform rules

系统 SHALL 将项目上下文置于平台安全规则和工作区强制目录规则之后，并置于用户补充提示词之前；项目上下文不得扩大工具权限、改变工作区路径边界或覆盖平台控制指令。

#### Scenario: Project context conflicts with a platform rule

- **WHEN** 项目上下文要求模型绕过平台目录或权限规则
- **THEN** 会话仍执行平台规则，冲突的项目内容不能改变工具权限或写入边界

#### Scenario: User prompt conflicts with project context

- **WHEN** 用户补充提示词要求删除或覆盖项目上下文
- **THEN** 项目上下文仍作为平台控制的项目规则保留，用户内容只能作为较低优先级的补充
