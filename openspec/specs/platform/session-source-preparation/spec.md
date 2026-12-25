# session-source-preparation Specification

## Purpose

让 Fork 通过新会话中的平台初始指令完成代码来源准备，同时保留程序对工作区、分支、权限和命令边界的控制，使 Clone 过程可见、可重试且不扩大模型权限。

## Requirements

### Requirement: Fork sessions receive a platform-generated source task

系统 SHALL 在存在非空 Git 来源配置的 Fork 工作区及其新会话准备完成后发送平台生成的来源准备任务；任务 SHALL 为每个仓库明确来源、目标相对目录 `git/<repo-name>` 和用户选择的分支，消息 SHALL 只发送一次，普通非 Git Fork 以及没有 Git 配置的副本不得生成 Git Clone/Checkout 指令。

#### Scenario: Start a multi-repository Git Fork session

- **WHEN** Git 工作区 Fork 成功创建目标工作区和会话，且项目存在 A、B 两条 Git 来源
- **THEN** 系统向该会话发送包含 A、B 来源、`git/A`、`git/B` 和各自分支的准备任务，用户可以观察每条任务结果

#### Scenario: Start a Git Fork session

- **WHEN** Git 工作区 Fork 成功创建目标工作区和会话，且项目存在非空 Git 来源地址
- **THEN** 系统向该会话发送包含来源和目标分支的初始 Clone/Checkout 任务，用户进入会话后可以看到任务及其结果

#### Scenario: Resume a Git Fork session

- **WHEN** 用户刷新或再次进入已经消费过初始准备任务的目标会话
- **THEN** 系统不重复发送同一条来源准备消息

#### Scenario: Start a Git Fork without a source address

- **WHEN** Git 工作区 Fork 成功但项目没有 Git 来源地址
- **THEN** 系统不发送 Git Clone/Checkout 指令，目标会话保留为无 Git 来源的工作区副本

#### Scenario: Start a non-Git Fork session

- **WHEN** 普通文件夹或空白探索 Fork 成功创建目标工作区和会话
- **THEN** 系统不发送 Git Clone/Checkout 指令，目标会话直接使用已复制的非 Git 工作区内容

### Requirement: Model source preparation remains inside platform boundaries

模型 SHALL 只能通过平台提供的工作区工具执行来源准备；工具调用 SHALL 被限制在目标工作区、允许的 Git 操作、每条仓库的 `git/<repo-name>` 目录和用户已授权的来源范围内，模型不得获得任意服务器路径或未授权凭据。对于项目初始化和平台可执行的来源准备，平台 SHALL 优先在服务端完成 Clone，并只向 Runtime 会话暴露不含凭据的准备结果。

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

- **WHEN** 平台为项目初始化准备私有 Git 来源并创建 Runtime Session
- **THEN** Runtime 只收到来源地址、目标目录和准备状态等非敏感上下文，不收到 SSH 私钥、Passphrase、HTTPS Token 或可复用的凭据文件
