# Spec Delta

## MODIFIED Requirements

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
