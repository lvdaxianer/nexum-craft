# workbench-real-api Specification

## Purpose
让工作台和项目工作区从后端真实资源聚合数据，并提供受控的文件、终端和交付入口，使页面刷新后仍能反映 SQLite 和 workspace root 中的实际状态。

## Requirements

### Requirement: Dashboard aggregates persisted resources

系统 SHALL 从当前平台的项目、工作区和任务数据聚合工作台统计、项目摘要和活动记录，不得返回静态 fixture 数据。

#### Scenario: Dashboard reflects persisted counts

- **WHEN** 用户打开工作台或点击刷新
- **THEN** 系统返回当前平台真实的项目数、工作区数、运行任务数、项目摘要和活动记录

#### Scenario: Dashboard has no resources

- **WHEN** 当前平台没有项目或工作区
- **THEN** 系统返回零值统计和空列表，前端展示明确空状态而不是示例项目

### Requirement: Coding workspace reads and writes real files

系统 SHALL 通过工作区代码接口读取文件树、文件内容和差异，并支持保存工作区 root 内的文件。

#### Scenario: Reload coding workspace

- **WHEN** 用户打开工作区代码工作台或刷新页面
- **THEN** 系统返回该工作区实际文件和任务状态，前端不显示未由接口返回的示例文件

#### Scenario: Save a workspace file

- **WHEN** 用户保存工作区 root 内的合法相对路径文件
- **THEN** 系统持久化文件内容并在下一次读取时返回相同内容

#### Scenario: Reject path traversal

- **WHEN** 用户提交绝对路径或包含 `..` 越过 workspace root 的路径
- **THEN** 系统返回参数或权限错误，不读取或写入宿主机路径

### Requirement: Terminal execution is controlled by the workspace boundary

系统 SHALL 将终端执行限定在目标工作区和受控执行器内，并返回可追踪的输出和状态。

#### Scenario: Execute an allowed workspace command

- **WHEN** 用户在可访问工作区提交允许的命令
- **THEN** 系统返回命令执行状态、退出码和脱敏输出，并关联工作区

#### Scenario: Reject an unsafe terminal request

- **WHEN** 用户提交越过工作区边界或不被执行策略允许的命令
- **THEN** 系统拒绝执行且不修改工作区外资源

### Requirement: Runtime pages use API states instead of fixture fallback

HTTP 模式下，工作台、项目、工作区和代码工作台页面 SHALL 只展示接口返回的数据，并分别处理加载中、空数据、错误和重试状态。

#### Scenario: API returns an empty result

- **WHEN** 真实接口成功返回空集合
- **THEN** 页面显示空状态，不回退到 mock 项目、工作区、文件或统计

#### Scenario: API fails and user retries

- **WHEN** 真实接口失败
- **THEN** 页面保留错误提示和重试操作，重试成功后用接口数据替换错误状态
