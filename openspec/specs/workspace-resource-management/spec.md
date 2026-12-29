# workspace-resource-management Specification

## Purpose
为项目提供可刷新、可恢复且受平台范围保护的工作区资源，使需求文档创建的项目能够继续进入真实工作区、快照和任务操作流程。

## Requirements

### Requirement: Workspaces are persistent project resources

系统 SHALL 将工作区持久化并关联到一个项目，支持按项目查询、详情查询、创建、克隆和删除。

#### Scenario: Create and reload a workspace

- **WHEN** 用户为一个可访问项目创建工作区
- **THEN** 系统持久化工作区并返回工作区 ID、项目 ID、状态和路径摘要；重新查询仍返回该工作区

#### Scenario: List workspaces by project

- **WHEN** 用户请求指定项目的工作区列表
- **THEN** 系统只返回该项目且属于当前平台的工作区，并按稳定时间顺序返回

#### Scenario: Clone an accessible workspace

- **WHEN** 用户对可访问工作区发起克隆
- **THEN** 系统创建新的工作区资源并保留来源工作区关联，原工作区内容和状态不被修改

### Requirement: Workspace actions have recoverable status

系统 SHALL 持久化工作区任务状态，并支持取消和重试操作；无效状态转换必须被拒绝。

#### Scenario: Cancel a running task

- **WHEN** 用户取消属于该工作区且处于运行中的任务
- **THEN** 系统记录任务已取消，并返回更新后的工作区任务状态

#### Scenario: Retry a failed task

- **WHEN** 用户重试属于该工作区且处于失败状态的任务
- **THEN** 系统创建或恢复一次可追踪的重试执行，并返回运行中或排队状态

#### Scenario: Reject an invalid task transition

- **WHEN** 用户取消已完成任务或重试未失败任务
- **THEN** 系统返回稳定业务错误，不改变任务状态

### Requirement: Workspace snapshots are scoped and restorable

系统 SHALL 支持工作区快照的创建、列表和恢复，并校验快照属于目标工作区。

#### Scenario: Create and restore a snapshot

- **WHEN** 用户为工作区创建快照后执行恢复
- **THEN** 系统恢复该快照关联的文件状态，并返回新的工作区状态和快照时间

#### Scenario: Reject a foreign snapshot

- **WHEN** 用户尝试将其它工作区的快照恢复到当前工作区
- **THEN** 系统拒绝请求且不改变当前工作区文件或状态

### Requirement: Workspace access is platform-scoped

系统 SHALL 对工作区、任务和快照的每次读取或变更校验当前平台和项目访问边界。

#### Scenario: Cross-platform workspace access is rejected

- **WHEN** 用户通过工作区 ID 请求其它平台的资源
- **THEN** 系统返回安全的未找到或无权限错误，不泄露资源详情

### Requirement: Workspace names can be renamed through a scoped update

系统 SHALL 提供独立的工作区名称修改能力，并在服务端校验工作区访问边界、名称非空、长度限制和同一项目内唯一性。

#### Scenario: Rename an accessible workspace

- **WHEN** 已认证用户使用合法且未占用的名称修改可访问工作区
- **THEN** 系统只更新该工作区名称并返回最新工作区资源

#### Scenario: Reject an invalid or duplicate workspace name

- **WHEN** 用户提交空名称、超长名称或项目内已存在的名称
- **THEN** 系统返回稳定的参数错误或冲突错误，且工作区名称保持不变

#### Scenario: Reject renaming an inaccessible workspace

- **WHEN** 用户尝试修改不属于当前平台或无权访问的工作区
- **THEN** 系统拒绝请求且不泄露工作区详情

### Requirement: Workspace rename is reflected across workspace surfaces

系统 SHALL 在重命名成功后将最新名称同步到工作区列表、工作区标签和当前会话的标题展示；当请求失败、超时或因服务不可达而无法建立连接时，系统 SHALL 停止提交中的 loading，保留用户输入，显示可理解的错误，并允许用户重试；不得让重命名界面无限停留在提交中状态。云端会话页的工作区标签 SHALL 提供右键重命名入口。

#### Scenario: Open rename from a project session tab

- **WHEN** 用户在云端会话页右击任意可访问的工作区标签
- **THEN** 系统阻止该标签区域的浏览器默认菜单，显示包含“重命名”的工作区菜单，并以被右击的工作区为目标

#### Scenario: Update all visible workspace labels after rename

- **WHEN** 重命名接口成功返回新的工作区名称
- **THEN** 所有引用该工作区 ID 的已加载展示区域更新名称，其他工作区和用户输入保持不变

#### Scenario: Preserve input after a failed rename

- **WHEN** 重命名请求失败
- **THEN** 重命名界面停止加载、保留用户输入并显示可理解的错误和重试入口

#### Scenario: Stop loading after an unreachable API

- **WHEN** 用户提交合法工作区名称，但真实 API 因服务停止或网络不可达而失败
- **THEN** 重命名弹窗停止 loading、保留输入并显示中文错误，用户可以再次点击保存

#### Scenario: Stop loading after a request timeout

- **WHEN** 用户提交合法工作区名称且真实 API 在默认请求 deadline 内没有返回
- **THEN** 客户端中止该请求，重命名弹窗停止 loading、保留输入并显示超时错误，用户可以再次点击保存

#### Scenario: Preserve existing success and server-error behavior

- **WHEN** 重命名 API 成功或返回服务端业务错误
- **THEN** 成功时仍只在确认成功后关闭弹窗并同步名称，业务错误时仍保留输入并显示服务端错误，不改变原有接口契约

### Requirement: Workspace layouts expose fixed directory boundaries

系统 SHALL 为每个工作区创建 `references/`、`artifacts/` 和 `other/`；Git 类型工作区额外创建 `git/`。工作区根目录仅作为容器，未注册目录默认不受平台管理。

#### Scenario: Create a fixed workspace layout

- **WHEN** 用户创建工作区
- **THEN** 固定目录存在且位于平台根目录边界内，`other/` 可读写但不进入版本和恢复范围

### Requirement: Workspace materials use a fixed upload boundary

系统 SHALL 将用户资料上传固定写入目标工作区的 `references/raw/`，上传入口不得接受任意工作区路径，也不得修改 `git/`、`artifacts/` 或工作区根目录。

#### Scenario: Upload a material into raw references

- **WHEN** 有权用户从工作区资料面板上传需求文档
- **THEN** 文件落在 `references/raw/` 下并进入现有 references 同步与版本管理范围

#### Scenario: Reject terminal upload route

- **WHEN** 客户端尝试调用旧终端上传接口或通过终端选择上传目录
- **THEN** 系统不提供该入口并返回稳定的接口不存在或不支持错误，不写入工作区文件

### Requirement: Workspace deletion removes managed physical resources

系统 SHALL 在删除已确认且可访问的工作区时，清理工作区目录、快照目录、任务和版本相关元数据；清理路径必须位于平台根目录边界内，重复清理不得覆盖其它工作区。

#### Scenario: Delete workspace resources safely

- **WHEN** 归档会话永久删除其工作区
- **THEN** 工作区下的 references、artifacts、git、其它受控目录和快照被清理，路径边界外的文件不受影响
