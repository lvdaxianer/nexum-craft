# session-source-preparation Specification

## Purpose

让 Fork 通过新会话中的平台初始指令完成代码来源准备，同时保留程序对工作区、分支、权限和命令边界的控制，使 Clone 过程可见、可重试且不扩大模型权限。

## Requirements

### Requirement: Fork sessions receive a platform-generated source task

系统 SHALL 在 Fork 工作区和会话准备完成后发送一条平台生成的初始消息，明确源项目、目标工作区和用户选择的分支；普通非 Git Fork 不得生成 Git Clone/Checkout 指令。

#### Scenario: Start a Git Fork session

- **WHEN** Git 工作区 Fork 成功创建目标工作区和会话
- **THEN** 系统向该会话发送包含来源和目标分支的初始 Clone/Checkout 任务，用户进入会话后可以看到任务及其结果

#### Scenario: Start a non-Git Fork session

- **WHEN** 普通文件夹或空白探索 Fork 成功创建目标工作区和会话
- **THEN** 系统不发送 Git Clone/Checkout 指令，目标会话直接使用已复制的非 Git 工作区内容

### Requirement: Model source preparation remains inside platform boundaries

模型 SHALL 只能通过平台提供的工作区工具执行来源准备；工具调用 SHALL 被限制在目标工作区、允许的 Git 操作和用户已授权的来源范围内，模型不得获得任意服务器路径或未授权凭据。

#### Scenario: Model executes the generated source task

- **WHEN** 模型处理平台生成的 Clone/Checkout 初始消息
- **THEN** Clone 和分支切换仅作用于目标工作区，执行状态和失败原因可在会话中观察

#### Scenario: Source preparation fails

- **WHEN** Clone、Checkout、网络或凭据操作失败
- **THEN** 会话展示安全的失败原因和下一步重试路径，目标工作区保留可恢复状态，不标记为成功
