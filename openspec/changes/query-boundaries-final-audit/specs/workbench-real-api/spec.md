# Spec Delta

## MODIFIED Requirements

### Requirement: Coding workspace reads and writes real files

系统 SHALL 通过工作区代码接口返回真实文件和目录元数据；文件树响应 SHALL 标识文本/二进制文件，但不得为了构造整棵树读取所有文本正文。系统 SHALL 提供按 `fileId` 读取单个文件正文的接口，正文读取继续受工作区根目录、隐藏 `.git/`、符号链接、编码和文件大小边界约束。

#### Scenario: Reload coding workspace metadata

- **WHEN** 用户打开工作区代码工作台或刷新页面
- **THEN** 系统返回实际文件和目录元数据，普通文本文件的 `content` 为空或缺省，不返回隐藏 `.git/` 元数据

#### Scenario: Select a file loads content lazily

- **WHEN** 用户选中一个合法的普通文本文件
- **THEN** 客户端调用单文件读取接口并缓存正文，文件树请求不携带其他文件的正文

#### Scenario: Read binary or directory content is rejected

- **WHEN** 用户通过单文件接口请求目录、二进制文件、隐藏 `.git/` 或工作区外路径
- **THEN** 系统返回稳定校验或资源错误，不返回文件正文
