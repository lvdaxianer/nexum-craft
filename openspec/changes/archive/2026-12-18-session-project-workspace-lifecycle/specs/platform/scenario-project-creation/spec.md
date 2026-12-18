# Spec Delta

## MODIFIED Requirements

### Requirement: Project creation applies an initial branch only to Git sources

系统 SHALL 允许 Git 项目为每条 Git 仓库指定首个工作区的初始分支；普通文件夹、空白探索和问答项目 SHALL 不展示、不提交且不应用 Git 分支。历史单仓库项目 SHALL 继续兼容旧 `source` 与 `branch` 字段。

#### Scenario: Create a Git project with multiple initial branches

- **WHEN** 用户为前端仓库填写 `main`、为后端仓库填写 `develop`
- **THEN** 初始化请求分别携带两个仓库的分支，工作区为每个仓库生成独立准备任务

#### Scenario: Create a Git project with an initial branch

- **WHEN** 用户创建 Git 项目并填写 `develop` 作为初始分支
- **THEN** 初始化请求携带该分支，首个工作区记录 `develop`

#### Scenario: Create a non-Git project without a branch

- **WHEN** 用户创建普通文件夹、空白探索或问答项目
- **THEN** 创建界面不显示初始分支，服务端忽略任何客户端伪造的分支值并记录“无 Git 分支”

#### Scenario: Preserve legacy source and branch

- **WHEN** 历史项目只保存单一 `source` 和 `branch`
- **THEN** 创建后的会话继续使用该来源和分支，不要求用户迁移后才能进入工作区

## ADDED Requirements

### Requirement: Project creation exposes usable capabilities to ordinary users

系统 SHALL 向已认证普通用户返回当前平台内已审核、已启用、已公开且未删除的模板、Prompt 和 Skill 选项；资源发布、编辑、下线和删除仍 SHALL 需要管理员权限。

#### Scenario: Ordinary user selects a published capability

- **WHEN** 普通用户打开项目创建页
- **THEN** 可选择可用的已发布资源，查询不返回无权限错误，也不展示未发布资源

#### Scenario: Ordinary user cannot manage capabilities

- **WHEN** 普通用户调用资源发布、编辑、下线或删除接口
- **THEN** 服务端返回 `403` 且不改变资源状态
