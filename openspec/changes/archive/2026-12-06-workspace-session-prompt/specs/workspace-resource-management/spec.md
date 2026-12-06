# Delta for workspace-resource-management

## ADDED Requirements

### Requirement: Workspace layouts expose fixed directory boundaries

系统 SHALL 为每个工作区创建 `references/`、`artifacts/` 和 `other/`；Git 类型工作区额外创建 `git/`。工作区根目录仅作为容器，未注册目录默认不受平台管理。

#### Scenario: Create a fixed workspace layout

- **WHEN** 用户创建工作区
- **THEN** 固定目录存在且位于平台根目录边界内，`other/` 可读写但不进入版本和恢复范围
