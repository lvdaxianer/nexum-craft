# workspace-git-branch-selection Specification

## Purpose

为 Git 工作区提供可确认、可恢复的远程分支选择能力，使 Fork 能使用用户明确选择的分支；非 Git 工作区不暴露或处理 Git 分支概念。

## Requirements

### Requirement: Git workspaces expose remote branches for Fork

系统 SHALL 仅为 Git 类型工作区提供远程分支查询；查询结果 SHALL 包含可选择的远程分支和当前工作区分支，且不得把远程 HEAD 指针伪装成可选分支。

#### Scenario: List remote branches for a Git workspace

- **WHEN** 已认证用户请求 Git 工作区的分支列表
- **THEN** 系统返回分支名称、当前分支和可用状态，列表不包含 `origin/HEAD -> ...` 等指针项

#### Scenario: Reject branch listing for a non-Git workspace

- **WHEN** 已认证用户请求普通文件夹或空白探索工作区的分支列表
- **THEN** 系统返回稳定的类型不支持错误，且不执行 Git 命令

### Requirement: Fork branch selection is type-aware

系统 SHALL 在 Git 工作区 Fork 时允许提交用户选择的分支；普通文件夹和空白探索 Fork SHALL 不展示分支选择，也不得提交或应用 Git 分支。

#### Scenario: Fork a Git workspace with a selected branch

- **WHEN** 用户为 Git 工作区选择 `origin/develop` 并确认 Fork
- **THEN** 新工作区请求携带该分支，Fork 会话上下文使用同一分支

#### Scenario: Fork a non-Git workspace without a branch

- **WHEN** 用户 Fork 普通文件夹或空白探索工作区
- **THEN** 界面不显示分支选择，请求不包含分支，结果标记为无 Git 分支

### Requirement: Branch listing degrades without blocking the current branch

系统 SHALL 在远程分支读取失败时返回可诊断的降级结果；若源工作区存在当前分支，调用方 SHALL 能使用当前分支继续 Fork，并获得重试提示。

#### Scenario: Remote branch listing fails

- **WHEN** Git 目录不存在、Git 命令失败或读取超时
- **THEN** 系统返回当前分支作为唯一降级选项、标记列表不可用并提供安全的失败消息，不暴露命令输出或路径细节

#### Scenario: Selected branch is no longer available

- **WHEN** Fork 请求提交一个不属于源工作区远程分支的分支
- **THEN** 系统拒绝创建 Fork，返回稳定的分支无效错误，且不创建半成品工作区
