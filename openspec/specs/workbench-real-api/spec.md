# workbench-real-api Specification

## Purpose
让工作台和项目工作区从后端真实资源聚合数据，并提供受控的文件、终端和交付入口，使页面刷新后仍能反映 SQLite 和 workspace root 中的实际状态。

## Requirements

### Requirement: Dashboard aggregates persisted resources

系统 SHALL 从当前平台的项目、工作区和任务数据聚合工作台统计、项目摘要和活动记录，不得返回静态 fixture 数据。统计卡片、项目摘要和活动记录 SHALL 由三个独立的模块接口提供；统计和项目聚合 SHALL 先批量读取所需数据，再在内存中聚合，禁止按单个工作区循环查询任务。

#### Scenario: Dashboard reflects persisted counts

- **WHEN** 用户打开工作台或点击刷新
- **THEN** 系统返回当前平台真实的项目数、工作区数、运行任务数、项目摘要和活动记录

#### Scenario: Dashboard has no resources

- **WHEN** 当前平台没有项目或工作区
- **THEN** 系统返回零值统计和空列表，前端展示明确空状态而不是示例项目

#### Scenario: Dashboard modules query independently

- **WHEN** 用户打开工作台
- **THEN** 统计卡片、最近项目和最近动态分别请求各自的工作台接口，一个模块的响应或失败不得阻塞其他模块

#### Scenario: Statistics aggregate tasks in batch

- **WHEN** 统计接口需要计算多个工作区的运行中任务
- **THEN** 系统批量读取相关任务结果并在内存中聚合 `QUEUED` 和 `PROCESSING` 状态，不得为每个工作区单独发起任务查询

### Requirement: Coding workspace reads and writes real files

系统 SHALL 通过工作区代码接口返回真实文件和目录元数据；文件树响应 SHALL 标识文本/二进制文件，但不得为了构造整棵树读取所有文本正文。系统 SHALL 提供按 `fileId` 读取单个文件正文的接口，正文读取继续受工作区根目录、隐藏 `.git/`、符号链接、编码和文件大小边界约束。

#### Scenario: Reload coding workspace

- **WHEN** 用户打开工作区代码工作台或刷新页面
- **THEN** 系统返回实际文件和目录元数据，包含普通 `git/` 目录及其子仓库，不返回 `.git/` 元数据或未由接口返回的示例文件；普通文本文件的 `content` 为空或缺省

#### Scenario: Save a workspace file

- **WHEN** 用户保存工作区 root 内的合法相对路径文本文件
- **THEN** 系统持久化文件内容并在下一次单文件读取时返回相同内容

#### Scenario: Identify binary files

- **WHEN** 工作区文件无法安全地按受支持文本编码读取，或文件超过可编辑大小限制
- **THEN** 文件列表返回 `binary: true` 或等价不可编辑标识，不返回不可靠的文本内容，且保存接口拒绝该文件

#### Scenario: Reject path traversal

- **WHEN** 用户提交绝对路径、包含 `..` 越过 workspace root 的路径或通过符号链接指向边界外的路径
- **THEN** 系统返回参数或权限错误，不读取或写入宿主机路径

#### Scenario: Select a file loads content lazily

- **WHEN** 用户选中一个合法的普通文本文件
- **THEN** 客户端调用单文件读取接口并缓存正文，文件树请求不携带其他文件的正文

#### Scenario: Read binary or directory content is rejected

- **WHEN** 用户通过单文件接口请求目录、二进制文件、隐藏 `.git/` 或工作区外路径
- **THEN** 系统返回稳定校验或资源错误，不返回文件正文

### Requirement: Terminal execution is controlled by the workspace boundary

系统 SHALL 将终端执行限定在目标工作区和受控执行器内，并返回可追踪的输出和状态。

#### Scenario: Execute an allowed workspace command

- **WHEN** 用户在可访问工作区提交允许的命令
- **THEN** 系统返回命令执行状态、退出码和脱敏输出，并关联工作区

#### Scenario: Reject an unsafe terminal request

- **WHEN** 用户提交越过工作区边界或不被执行策略允许的命令
- **THEN** 系统拒绝执行且不修改工作区外资源

### Requirement: Runtime pages use API states instead of fixture fallback

HTTP 模式下，工作台、项目、工作区和代码工作台页面 SHALL 只展示接口返回的数据，并分别处理加载中、空数据、错误和重试状态。工作台的统计、项目和活动模块 SHALL 分别维护自己的加载和错误状态。

#### Scenario: API returns an empty result

- **WHEN** 真实接口成功返回空集合
- **THEN** 页面显示空状态，不回退到 mock 项目、工作区、文件或统计

#### Scenario: API fails and user retries

- **WHEN** 真实接口失败
- **THEN** 页面保留错误提示和重试操作，重试成功后用接口数据替换错误状态

#### Scenario: One dashboard module fails

- **WHEN** 最近动态接口失败而统计或最近项目接口成功
- **THEN** 最近动态模块显示自己的错误和重试操作，其他已成功模块继续显示数据

#### Scenario: Dashboard modules show independent skeletons

- **WHEN** 工作台三个接口处于不同的加载阶段
- **THEN** 每个模块只显示自己的骨架屏或已加载内容，不因其他模块仍在请求而隐藏已完成模块

### Requirement: Coding workspace files can be deleted safely

系统 SHALL 允许有权用户删除工作区根目录内的文件或目录；目录删除 SHALL 递归处理，工作区根目录、边界外路径和仓库隐藏 `.git/` 元数据 SHALL 不可删除。

#### Scenario: Delete a workspace file

- **WHEN** 用户确认删除工作区内的普通文件
- **THEN** 系统删除该文件、记录审计和同步变更，并返回成功状态

#### Scenario: Delete a workspace directory recursively

- **WHEN** 用户确认删除工作区内的普通目录
- **THEN** 系统递归删除该目录及其子项，文件树刷新后不再返回这些路径

#### Scenario: Reject unsafe or root deletion

- **WHEN** 用户请求删除工作区根目录、`.git/`、边界外路径或不存在/不可访问的目标
- **THEN** 系统返回稳定错误，不删除其它工作区或宿主机文件
