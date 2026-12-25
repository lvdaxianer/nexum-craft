# platform/project-multi-repository Specification

## Purpose

让一个项目能够在同一工作区内安全管理多个相互独立的 Git 仓库，并对每个仓库的目录、分支、准备结果和失败重试提供可观察的边界。

## Requirements

### Requirement: Projects accept multiple Git repositories

系统 SHALL 允许代码交付项目提交一个或多个 Git 仓库配置；每个配置 SHALL 包含非空来源地址、可选用途标签和初始分支，仓库配置之间 SHALL 具有稳定顺序和唯一来源/目标目录。

#### Scenario: Create a project with frontend and backend repositories

- **WHEN** 用户提交前端仓库和后端仓库两个有效 Git 配置
- **THEN** 系统保存两条仓库配置，并在项目初始化响应中返回各自的来源、分支和准备状态

#### Scenario: Reject duplicate repository targets

- **WHEN** 多条仓库配置解析出相同目标目录或重复来源
- **THEN** 系统返回稳定的校验错误且不创建部分项目资源

### Requirement: Repository directories are derived inside git

系统 SHALL 从远程地址最后一个非空路径段派生仓库目录名，去除末尾 `.git` 后将仓库准备到 `git/<repo-name>`；派生结果 SHALL 不能包含路径分隔符、`.`、`..` 或越过工作区边界。

#### Scenario: Clone repository A into its derived directory

- **WHEN** 用户提交 `https://example.com/team/A.git`
- **THEN** 来源准备目标为当前工作区内的 `git/A`，不得将文件直接写入 `git/` 根目录

#### Scenario: Reject unsafe repository name

- **WHEN** 来源地址无法派生安全非空目录名
- **THEN** 系统拒绝该仓库配置且不执行 Clone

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

### Requirement: Legacy single-source projects remain readable

系统 SHALL 将历史项目中的单一 Git 来源兼容解释为一条仓库配置；历史项目打开会话和工作区时 SHALL 不要求用户重新填写来源。

#### Scenario: Open a legacy single-source project

- **WHEN** 历史项目只有旧 `source` 和 `branch` 字段
- **THEN** 项目详情和会话初始化返回一条等价仓库配置，并继续使用原来源和分支
