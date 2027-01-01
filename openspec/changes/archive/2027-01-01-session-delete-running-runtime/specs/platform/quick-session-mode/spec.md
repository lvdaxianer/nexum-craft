# Spec Delta

## MODIFIED Requirements

### Requirement: Archived sessions are managed separately

系统 SHALL 支持归档、独立归档管理、恢复和永久删除；归档会话 SHALL 从普通会话列表排除，归档期间聊天和工作区写操作 SHALL 被拒绝，恢复成功后 SHALL 恢复可写状态。永久删除 SHALL 只接受归档会话；删除运行中的归档会话时 SHALL 先停止其活动 Runtime 执行，再移除平台记录、Runtime 会话、工作区目录和快照。

#### Scenario: Archive a session

- **WHEN** 用户确认归档活动会话
- **THEN** 会话进入归档管理列表，当前聊天显示只读状态，新的 prompt、终端和文件写入被拒绝

#### Scenario: Restore an archived session

- **WHEN** 用户在归档管理中恢复会话
- **THEN** 会话回到活动列表并重新允许聊天和工作区操作

#### Scenario: Permanently delete an archived session

- **WHEN** 用户在归档管理中确认永久删除归档会话
- **THEN** 系统停止该会话仍在运行的 Runtime 执行，删除会话记录、Runtime 会话、工作区目录、快照和关联持久化元数据，且归档列表增量移除该会话

#### Scenario: Reject permanent deletion of active session

- **WHEN** 调用方尝试永久删除活动会话
- **THEN** 系统返回稳定冲突错误且不改变会话、Runtime 或工作区

#### Scenario: Recover from physical cleanup failure

- **WHEN** 停止执行、工作区或 Runtime 清理失败
- **THEN** 系统保留归档会话记录，返回可理解且可重试的错误，重复重试不得重复删除已清理资源

### Requirement: Permanent deletion requires explicit confirmation and safe access

系统 SHALL 对永久删除使用会话资源路径和当前平台/操作者访问校验；客户端 SHALL 在请求期间禁用重复触发，确认文案 SHALL 告知删除运行中的会话会停止后台任务，只有服务端成功后才从列表移除。

#### Scenario: Confirm before deletion

- **WHEN** 用户点击归档会话的删除入口
- **THEN** 页面先显示明确说明会话、磁盘工作区和运行中后台任务都会被删除或停止的确认面板，不直接发送删除请求

#### Scenario: Delete is idempotent after completion

- **WHEN** 已完成永久删除的会话再次收到相同删除请求
- **THEN** 系统返回幂等成功或安全的未找到结果，不创建或恢复任何资源
