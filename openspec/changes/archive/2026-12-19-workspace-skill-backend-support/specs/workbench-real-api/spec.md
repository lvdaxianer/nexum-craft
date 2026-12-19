# Spec Delta

## MODIFIED Requirements

### Requirement: Coding workspace reads and writes real files

系统 SHALL 通过工作区代码接口读取工作区根目录下的真实文件树和文件内容，并支持保存工作区 root 内的文本文件；响应 SHALL 标识不可安全编辑的二进制文件，且不得将仓库隐藏 `.git/` 元数据作为普通文件返回。

#### Scenario: Reload coding workspace

- **WHEN** 用户打开工作区代码工作台或刷新页面
- **THEN** 系统返回该工作区实际文件和目录，包含普通 `git/` 目录及其子仓库，不返回 `.git/` 元数据或未由接口返回的示例文件

#### Scenario: Save a workspace file

- **WHEN** 用户保存工作区 root 内的合法相对路径文本文件
- **THEN** 系统持久化文件内容并在下一次读取时返回相同内容

#### Scenario: Identify binary files

- **WHEN** 工作区文件无法安全地按受支持文本编码读取，或文件超过可编辑大小限制
- **THEN** 文件列表返回 `binary: true` 或等价不可编辑标识，不返回不可靠的文本内容，且保存接口拒绝该文件

#### Scenario: Reject path traversal

- **WHEN** 用户提交绝对路径、包含 `..` 越过 workspace root 的路径或通过符号链接指向边界外的路径
- **THEN** 系统返回参数或权限错误，不读取或写入宿主机路径

## ADDED Requirements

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
