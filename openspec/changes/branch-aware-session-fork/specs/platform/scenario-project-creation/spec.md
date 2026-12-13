# Spec Delta

## ADDED Requirements

### Requirement: Project creation applies an initial branch only to Git sources

系统 SHALL 允许 Git 项目指定首个工作区的初始分支；普通文件夹、空白探索和问答项目 SHALL 不展示、不提交且不应用 Git 分支。

#### Scenario: Create a Git project with an initial branch
- **WHEN** 用户创建 Git 项目并填写 `develop` 作为初始分支
- **THEN** 初始化请求携带该分支，首个工作区记录 `develop`

#### Scenario: Create a non-Git project without a branch
- **WHEN** 用户创建普通文件夹、空白探索或问答项目
- **THEN** 创建界面不显示初始分支，服务端忽略任何客户端伪造的分支值并记录“无 Git 分支”
