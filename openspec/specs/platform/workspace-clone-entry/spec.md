# workspace-clone-entry Specification

## Purpose

让用户可以从项目抽屉或当前会话直接克隆一个独立工作区会话，并根据项目是否有可用 Git 来源决定是否进入分支选择和代码准备流程。

## Requirements

### Requirement: Workspace clone is reachable from project and session surfaces

系统 SHALL 在项目抽屉的活动工作区行提供“克隆会话”入口，并在当前会话的工作区标签上提供包含同名操作的受限右键菜单；两个入口 SHALL 使用相同的克隆流程。

#### Scenario: Clone from the project drawer

- **WHEN** 用户在项目抽屉的活动工作区上选择“克隆会话”
- **THEN** 系统打开克隆表单并保留来源工作区上下文

#### Scenario: Clone from the session workspace menu

- **WHEN** 用户右键当前会话的工作区标签并选择“克隆会话”
- **THEN** 系统打开与项目抽屉相同的克隆表单，且浏览器默认菜单只在该标签区域被阻止

### Requirement: Clone form is source-aware

系统 SHALL 仅在工作区属于 Git 项目且项目配置了非空 Git 地址时展示目标分支选择；其他工作区 SHALL 隐藏分支选择并按无 Git 来源副本处理。

#### Scenario: Git source with branches

- **WHEN** Git 项目存在非空来源地址且分支查询成功
- **THEN** 克隆表单展示可选分支、当前分支和重试状态

#### Scenario: Git project without an address

- **WHEN** Git 项目来源地址为空
- **THEN** 克隆表单不展示分支选择，并提示本次只创建工作区副本、不执行 Git Clone/Checkout

#### Scenario: Non-Git workspace

- **WHEN** 普通文件夹或空白工作区被克隆
- **THEN** 克隆表单不展示分支选择，也不提交 Git 分支

### Requirement: Clone creates an independent session with recoverable feedback

系统 SHALL 在确认克隆时阻止重复提交，成功后创建独立工作区并进入其会话；失败时 SHALL 保留用户输入、显示可理解的原因并允许重试。

#### Scenario: Clone succeeds

- **WHEN** 用户提交有效名称和可用目标分支（若需要）
- **THEN** 系统创建独立工作区，关闭克隆表单并进入新会话

#### Scenario: Clone fails

- **WHEN** 名称冲突、分支失效或服务请求失败
- **THEN** 系统不创建半成品工作区，克隆表单保持可操作并提供重试路径
