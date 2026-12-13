# platform/project-metadata-editing Specification

## Purpose
定义项目名称和描述在项目设置中的可编辑边界、保存反馈、失败恢复与跨项目视图状态同步行为，确保资料修改可追踪且不会丢失用户草稿。

## Requirements

### Requirement: Active projects expose editable name and description

系统 SHALL 在未归档项目的项目设置中提供编辑项目名称和项目描述的入口；已归档项目 SHALL 不提供该入口。

#### Scenario: Open active project metadata editor

- **WHEN** 用户打开未归档项目的项目设置
- **THEN** 页面展示可编辑的项目名称、项目描述以及取消和保存操作

#### Scenario: Archived project remains read-only

- **WHEN** 用户打开已归档项目的项目设置
- **THEN** 页面不展示编辑操作，名称和描述保持只读，归档和删除操作不受影响

### Requirement: Saving metadata uses the existing project update contract

系统 SHALL 使用项目 ID 调用 `PUT /api/v1/projects/{id}` 保存名称和描述，并携带现有项目所需的场景、类型、来源及两个模型绑定；服务端成功响应后 SHALL 以响应中的项目资料为准更新前端状态。

#### Scenario: Save valid metadata

- **WHEN** 用户提交合法名称和描述且更新请求成功
- **THEN** 编辑器退出编辑状态，抽屉标题、项目设置内容、项目详情缓存和项目列表中的同一项目均显示服务端返回值

#### Scenario: Prevent repeated save

- **WHEN** 保存请求尚未完成时用户再次点击保存
- **THEN** 保存操作保持忙碌且不发送第二个更新请求

### Requirement: Failed saves preserve user input and recovery context

系统 SHALL 在更新失败时停止忙碌状态、保留用户输入和编辑器上下文，并展示说明失败原因且可再次提交的错误反馈。

#### Scenario: Recover after update failure

- **WHEN** 更新请求返回错误
- **THEN** 编辑器仍保持打开，输入内容不被服务端旧值覆盖，用户修正或重试后可以再次保存
