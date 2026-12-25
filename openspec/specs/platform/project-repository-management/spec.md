# platform/project-repository-management Specification

## Purpose
让用户在项目创建完成后继续维护 Git 仓库，并把新增来源的同步状态呈现在每个工作区。该能力保持已有工作区内容稳定，同时为用户发起 AI 增量同步提供明确入口。

## Requirements

### Requirement: Project repository configuration can be maintained after creation

系统 SHALL 为未归档项目提供读取、添加、更新和移除 Git 仓库配置的项目管理能力；每次变更 SHALL 原子校验来源、分支、用途和派生目录，并返回完整的最新仓库列表。

#### Scenario: Add a repository to an existing project

- **WHEN** 用户提交有效的 Git 来源、分支和用途
- **THEN** 系统保存新仓库配置，返回新的仓库标识、来源、分支、用途、目录名和 `PENDING` 状态

#### Scenario: Reject an invalid repository update

- **WHEN** 来源为空、分支非法、目录重复或项目已归档
- **THEN** 系统返回稳定错误码，原项目配置和工作区状态保持不变

### Requirement: Existing workspaces expose repository drift

系统 SHALL 对项目仓库配置与工作区已同步仓库进行比较，并为缺少仓库的工作区返回待同步列表；读取状态不得修改工作区文件。

#### Scenario: A new repository is pending in existing workspaces

- **WHEN** 项目新增仓库且已有工作区没有对应目录
- **THEN** 项目管理和工作区管理响应标记该仓库为待同步，并提供发起 AI 同步所需的工作区和仓库标识

#### Scenario: Removing a repository preserves workspace files

- **WHEN** 用户移除项目中的仓库关联
- **THEN** 新工作区不再准备该仓库，已有工作区中的目录和文件保持不变

### Requirement: Repository management protects concurrent updates

系统 SHALL 使用项目级版本或等价的条件更新保护仓库列表的并发编辑；重复提交同一变更 SHALL 幂等，过期版本 SHALL 返回冲突而不覆盖较新的配置。

#### Scenario: Concurrent repository edits

- **WHEN** 两个管理请求基于同一旧版本同时修改仓库列表
- **THEN** 一个请求成功，另一个请求返回可识别的冲突错误并保留已成功的配置
