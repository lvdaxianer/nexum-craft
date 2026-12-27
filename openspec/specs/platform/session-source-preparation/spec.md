# session-source-preparation Specification

## Purpose

让 Fork 通过新会话中的平台初始指令完成代码来源准备，同时保留程序对工作区、分支、权限和命令边界的控制，使 Clone 过程可见、可重试且不扩大模型权限。

## Requirements

### Requirement: Fork sessions receive a platform-generated source task

系统 SHALL 在新工作区会话准备完成后发送平台生成的 AI 来源准备任务；已有工作区只有在用户发起同步时才发送增量任务。任务 SHALL 为每个仓库明确来源、目标相对目录 `git/<repo-name>` 和用户选择的分支，消息 SHALL 只发送一次。会话刷新或恢复时，系统 SHALL 以工作区真实文件树中已存在的目标目录作为已完成依据，不得因服务端遗留的处理中状态重新展示或发送已完成仓库任务。

#### Scenario: Start a multi-repository Git Fork session

- **WHEN** Git 项目新建工作区并建立会话，且项目存在 A、B 两条 Git 来源
- **THEN** 系统向该会话发送包含 A、B 来源、`git/A`、`git/B` 和各自分支的 AI 准备任务，用户可以观察每条任务结果

#### Scenario: Start a Git Fork session

- **WHEN** Git 工作区 Fork 成功创建目标工作区和会话，且项目存在非空 Git 来源地址
- **THEN** 系统向该会话发送包含来源、目录和分支的初始 AI Clone/Checkout 任务，用户进入会话后可以看到任务及其结果

#### Scenario: Resume a Git Fork session

- **WHEN** 用户刷新或再次进入已经消费过来源准备任务的会话
- **THEN** 系统根据工作区真实文件树恢复已落地仓库为完成状态，不重复发送已经完成的仓库任务，只保留失败或待同步仓库的重试入口

#### Scenario: Refresh after all repositories are cloned

- **WHEN** A、B 仓库已经分别落地到 `git/A`、`git/B`，但会话绑定仍返回旧的 `PROCESSING` 状态，用户刷新会话页
- **THEN** 页面不得再次显示 A、B 为“AI 处理中”，且不得重新发送 A、B 的 Clone/Checkout 指令

#### Scenario: Start a Git Fork without a source address

- **WHEN** Git 工作区没有有效仓库配置
- **THEN** 系统不发送 Git Clone/Checkout 指令，目标会话保留为无 Git 来源的工作区

#### Scenario: Sync a new repository in an existing workspace

- **WHEN** 项目新增 C 仓库且已有工作区没有 C，用户点击“让 AI 同步”
- **THEN** 系统只向该工作区会话发送 C 的 Clone/Checkout 任务，A、B 的工作树和会话上下文保持不变

#### Scenario: Start a non-Git Fork session

- **WHEN** 普通文件夹或空白探索 Fork 成功创建目标工作区和会话
- **THEN** 系统不发送 Git Clone/Checkout 指令，目标会话直接使用已复制的非 Git 工作区内容

### Requirement: Model source preparation remains inside platform boundaries

模型 SHALL 只能通过平台提供的工作区工具执行来源准备；工具调用 SHALL 被限制在目标工作区、允许的 Git 操作、每条仓库的 `git/<repo-name>` 目录和用户已授权的来源范围内，模型不得获得任意服务器路径或未授权凭据。

#### Scenario: Model executes the generated source task

- **WHEN** 模型处理平台生成的多仓库 Clone/Checkout 任务
- **THEN** 每条 Clone 和分支切换仅作用于目标工作区对应目录，执行状态和失败原因可在会话中观察

#### Scenario: Source preparation fails partially

- **WHEN** A、B 仓库准备成功而 C 仓库因网络或凭据失败
- **THEN** 会话保留 A、B 的成功结果，将 C 标记为失败并提供只重试 C 的路径，不将整个准备批次标记为成功

#### Scenario: Source preparation fails

- **WHEN** Clone、Checkout、网络或凭据操作失败
- **THEN** 会话展示安全的失败原因和下一步重试路径，目标工作区保留可恢复状态，不标记为成功

#### Scenario: Runtime does not receive user Git secrets

- **WHEN** 平台向 AI 发送来源准备任务
- **THEN** 消息只包含来源、分支、用途和相对目标目录，Runtime 不接收 Token、Passphrase、SSH 私钥或服务器绝对路径
