# workspace-resource-management Specification

## Purpose

定义工作区永久删除的确认、访问边界、物理资源清理和幂等行为，确保删除目标工作区不会影响项目或其它工作区。

## Requirements

### Requirement: Workspace deletion removes managed physical resources

系统 SHALL 仅在用户明确确认且目标工作区可访问时永久删除工作区，并清理该工作区的会话、消息、任务、快照、版本元数据、资料、产物、代码目录和其它受控物理资源；清理路径必须位于平台根目录边界内，重复清理不得覆盖项目或其它工作区。

#### Scenario: Deletion requires explicit confirmation

- **WHEN** 用户从工作区操作入口发起删除
- **THEN** 系统展示不可恢复的确认提示和将被删除的资源范围，在用户确认前不删除数据库记录、会话或物理文件

#### Scenario: Cancel deletion preserves the workspace

- **WHEN** 用户关闭确认提示或选择取消删除
- **THEN** 工作区、会话、任务、快照、版本和物理目录均保持不变

#### Scenario: Delete workspace resources safely

- **WHEN** 用户确认删除可访问的工作区
- **THEN** 工作区下的会话消息、任务、references、artifacts、git、其它受控目录、快照、版本及关联元数据被清理，项目和其它工作区不受影响

#### Scenario: Reject deletion outside the access boundary

- **WHEN** 用户尝试删除不属于当前平台或无权访问的工作区
- **THEN** 系统返回稳定的未找到或无权限错误，不删除任何会话、资源或物理目录

#### Scenario: Repeat cleanup does not cross workspace boundaries

- **WHEN** 删除流程被重试或清理任务重复执行
- **THEN** 已删除资源保持删除状态，平台根目录之外以及其它工作区的文件和元数据不受影响
