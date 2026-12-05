# Spec Delta

## Purpose

为项目提供可恢复的云端初始化流程，确保项目、首个工作区、参考资料目录和首个会话在同一业务边界内创建，并且任何失败都能重试、补偿或明确呈现。

## ADDED Requirements

### Requirement: Platform root is a mandatory creation boundary

系统 SHALL 在项目创建前校验平台根目录非空、路径合法、可创建且可写；校验失败时不得创建项目或工作区。

#### Scenario: Reject an empty platform root

- **WHEN** 平台根目录为空或仅包含空白字符
- **THEN** 创建接口返回 `ROOT_INVALID`，前端禁用创建动作且不写入项目数据

#### Scenario: Reject an unavailable platform root

- **WHEN** 根目录不存在且无法创建、不是目录或当前服务账号不可写
- **THEN** 创建接口返回 `ROOT_UNAVAILABLE`，并保留可修正的字段错误信息

### Requirement: Provisioning uses a project and workspace directory boundary

系统 SHALL 将项目资源放置在 `<platformRoot>/<projectId>/<workspaceId>/` 下，并在初始化时创建 `references/`；只有选择并成功准备代码来源时才创建可选的 `git/`，生成物必须使用独立的 `artifacts/`。

#### Scenario: Initialize a QA project

- **WHEN** 用户创建 AI 问答项目并完成根目录、双模型和项目资料校验
- **THEN** 系统创建项目和首个工作区，在工作区下创建 `references/`，且不创建 `git/`

#### Scenario: Initialize a delivery project with Git

- **WHEN** 用户创建代码交付项目并选择 Git 仓库或已有目录
- **THEN** 系统将代码来源准备到工作区的 `git/`，同时保留 `references/` 和独立的 `artifacts/` 边界

#### Scenario: Reject an escaped resource path

- **WHEN** 任何项目或工作区路径解析后越过平台根目录
- **THEN** 系统返回安全的路径错误，不创建或修改根目录之外的资源

### Requirement: Project creation provisions the first workspace and session

系统 SHALL 在创建项目成功响应前完成首个工作区、参考资料目录和首个 Nexum 会话绑定，并返回可直接打开的会话入口。

#### Scenario: Enter the first session after creation

- **WHEN** 项目初始化的所有检查点成功
- **THEN** 响应返回项目 ID、工作区 ID、会话 ID、初始化状态 `READY` 和会话入口，前端直接进入会话页

#### Scenario: Retry a failed session step

- **WHEN** 项目、工作区和文件已创建但会话创建失败，用户携带同一幂等键重试
- **THEN** 系统从未完成检查点继续，复用已创建资源，不重复创建项目或工作区

### Requirement: Provisioning is idempotent and compensatable

系统 SHALL 为项目初始化接受幂等键，持久化检查点和失败原因，并支持按检查点重试或安全补偿，避免留下不可识别的半成品。

#### Scenario: Repeat the same creation request

- **WHEN** 同一平台使用相同幂等键重复提交完全相同的创建请求
- **THEN** 系统返回原初始化结果，不重复创建项目、工作区、目录或会话

#### Scenario: Reject an idempotency conflict

- **WHEN** 同一幂等键对应的请求内容与首次请求不同
- **THEN** 系统返回 `IDEMPOTENCY_CONFLICT`，不改变首次请求结果

#### Scenario: Surface an unrecoverable initialization failure

- **WHEN** 某个检查点失败且重试或补偿均无法完成
- **THEN** 系统将初始化标记为 `FAILED`，返回失败检查点和恢复建议，不把项目伪装成可用状态
