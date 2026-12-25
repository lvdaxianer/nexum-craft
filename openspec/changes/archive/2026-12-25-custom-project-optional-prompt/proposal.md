# Proposal

## Why

当前项目创建页把“自定义组合”的 Prompt 错误地当成必选项，导致用户无法只使用 Git 仓库进入自定义工作场景。场景模板与自定义组合是两条不同路径：模板必须自带 Prompt，但自定义组合应允许用户明确不注入项目级 Prompt。

## What Changes

- 自定义能力组合允许不选择 Prompt；Prompt 仍可选，Skill 仍可选。
- 场景模板模式继续要求选择可用的已发布模板，并使用模板自带 Prompt。
- `CUSTOM + Git + 无 Prompt` 可以完成项目创建、工作区初始化和会话绑定。
- 无项目级 Prompt 时只使用平台内置工作区会话规则；有 Skill 时仍保存并注入 Skill 快照。
- 更新项目创建页提示、项目创建 API 契约和场景项目创建规范。

## Capabilities

### New Capabilities

- 无。

### Modified Capabilities

- `platform/scenario-project-creation`: 自定义项目不再强制绑定 Prompt；模板模式继续要求模板自带 Prompt，并定义无 Prompt 时的会话行为。

## Impact

前端项目创建页和能力选择组件；项目创建/初始化 API、项目能力快照服务、数据库迁移和会话 Prompt 注入；`apis/project-management.md`、前后端相关测试。
