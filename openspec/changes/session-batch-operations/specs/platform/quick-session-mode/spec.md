# Spec Delta

## MODIFIED Requirements

### Requirement: Archived sessions are managed separately

系统 SHALL 支持归档、独立归档管理、恢复和永久删除；归档会话 SHALL 从普通会话列表排除，归档期间聊天和工作区写操作 SHALL 被拒绝，恢复成功后 SHALL 恢复可写状态。永久删除 SHALL 只接受归档会话，并在成功后移除平台记录、Runtime 会话、工作区目录和快照。批量归档和批量删除 SHALL 只作用于调用方有权访问的会话，并返回每个会话的处理结果。

#### Scenario: Archive a session

- **WHEN** 用户确认归档活动会话
- **THEN** 会话进入归档管理列表，当前聊天显示只读状态，新的 prompt、终端和文件写入被拒绝

#### Scenario: Restore an archived session

- **WHEN** 用户在归档管理中恢复会话
- **THEN** 会话回到活动列表并重新允许聊天和工作区操作

#### Scenario: Permanently delete an archived session

- **WHEN** 用户在归档管理中确认永久删除归档会话
- **THEN** 系统删除会话记录、Runtime 会话、工作区目录、快照和关联持久化元数据，且归档列表增量移除该会话

#### Scenario: Reject permanent deletion of active session

- **WHEN** 调用方尝试永久删除活动会话
- **THEN** 系统返回稳定冲突错误且不改变会话、Runtime 或工作区

#### Scenario: Recover from physical cleanup failure

- **WHEN** 工作区或 Runtime 清理失败
- **THEN** 系统保留归档会话记录，返回可理解且可重试的错误，重复重试不得重复删除已清理资源

#### Scenario: Batch archive active sessions

- **WHEN** 用户在活动会话列表选择一个或多个当前页会话并确认批量归档
- **THEN** 服务端只归档当前平台和操作者有权访问的活动会话，成功项从活动列表移除，失败项保留并返回逐项失败原因

#### Scenario: Batch delete archived sessions

- **WHEN** 用户在归档会话列表选择一个或多个当前页会话并确认批量永久删除
- **THEN** 服务端只删除当前平台和操作者有权访问的归档会话，成功项清理 Runtime、工作区和平台记录，失败项保留并返回逐项失败原因

#### Scenario: Reject mixed-scope batch IDs

- **WHEN** 批量请求包含不属于当前平台或操作者范围的会话 ID
- **THEN** 系统不得改变越权会话，并为该 ID 返回稳定的未找到或无权限结果

#### Scenario: Batch size is bounded

- **WHEN** 批量请求包含超过服务端上限的会话 ID
- **THEN** 系统拒绝整个请求并返回稳定的参数校验错误，不改变任何会话

### Requirement: Permanent deletion requires explicit confirmation and safe access

系统 SHALL 对永久删除使用会话资源路径和当前平台/操作者访问校验；客户端 SHALL 在请求期间禁用重复触发，只有服务端成功后才从列表移除。批量永久删除 SHALL 使用一次确认说明影响的会话数量，并在部分失败时保留失败项和重试上下文。

#### Scenario: Confirm before deletion

- **WHEN** 用户点击归档会话的删除入口
- **THEN** 页面先显示明确说明会话和磁盘工作区都会被删除的确认面板，不直接发送删除请求

#### Scenario: Delete is idempotent after completion

- **WHEN** 已完成永久删除的会话再次收到相同删除请求
- **THEN** 系统返回幂等成功或安全的未找到结果，不创建或恢复任何资源

#### Scenario: Batch delete requires one explicit confirmation

- **WHEN** 用户启动批量永久删除
- **THEN** 页面显示选中数量和会话/磁盘工作区永久删除后果，用户确认前不发送批量请求

#### Scenario: Batch action remains safe while pending

- **WHEN** 批量归档或批量删除请求正在处理
- **THEN** 批量操作按钮保持加载并禁用重复触发，成功前不清空选择或移除列表项

#### Scenario: Batch partial failure is recoverable

- **WHEN** 批量操作中部分会话成功、部分会话失败
- **THEN** 页面只移除成功项，保留失败项并显示成功数、失败数和可再次执行的操作
