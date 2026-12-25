# Spec Delta

## MODIFIED Requirements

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
