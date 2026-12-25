# Spec Delta

## MODIFIED Requirements

### Requirement: Repository preparation is independently observable and retryable

系统 SHALL 为每条仓库配置返回 `PENDING`、`PROCESSING`、`READY` 或 `FAILED` 状态；失败状态 SHALL 包含稳定错误码和可重试标志，重试 SHALL 只处理失败仓库。对私有来源，系统 SHALL 按当前用户的 Git 地址前缀自动匹配凭据，且不得将凭据写入仓库配置或返回给客户端。

#### Scenario: Retry only failed repository

- **WHEN** A、B 已准备成功而 C 准备失败，用户发起重试
- **THEN** 系统保留 A、B，只重试 C，且不重新 Clone A、B

#### Scenario: Do not overwrite an existing target

- **WHEN** 目标目录已经存在且不是当前仓库的有效工作树
- **THEN** 系统将该仓库标记为冲突失败，不覆盖目录并提供可理解的修复提示

#### Scenario: Match the current user's private repository credential

- **WHEN** 当前用户配置了与私有仓库来源匹配的 SSH 或 HTTPS 凭据并初始化项目
- **THEN** 系统在服务端使用匹配凭据准备仓库，仓库状态进入 `READY`，凭据不出现在请求 URL、命令参数、日志或 Runtime Prompt 中

#### Scenario: Missing credential remains recoverable

- **WHEN** 私有仓库没有匹配的启用凭据，或凭据认证失败
- **THEN** 系统将该仓库标记为 `FAILED` 并返回稳定错误码，用户补充凭据后可以重试失败仓库而不影响已成功仓库
