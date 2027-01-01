# platform/quick-session-mode Specification

## Purpose
定义独立会话模式的创建、列表、标签、归档、恢复和 Fork 行为，使用户可以不进入项目模式就开始并持续管理一次完整的 Agent 会话。

## Requirements

### Requirement: Quick sessions are independent from project mode

系统 SHALL 提供独立的会话模式入口；快速会话 SHALL 自动拥有受控临时工作区，但 SHALL NOT 出现在项目列表、项目统计或项目工作区列表中。

#### Scenario: Create a quick session

- **WHEN** 用户点击“创建会话”
- **THEN** 系统创建一个临时工作区和 Runtime Session，返回标题为“新会话”的活动会话，并直接进入会话聊天页面

#### Scenario: Project mode excludes quick sessions

- **WHEN** 用户查询项目列表、项目统计或项目工作区
- **THEN** 响应不包含会话模式创建的临时工作区或会话

### Requirement: Quick session bridge resolves platform and Runtime identifiers

快速会话桥接 SHALL 使用平台会话标识定位当前用户资源，并将内部请求中的会话标识转换为该会话绑定的 Runtime Session ID 后再转发。

#### Scenario: Platform session identifier can send a prompt

- **WHEN** 已创建的活动快速会话通过 `/sessions/{platformSessionId}/nexum/**` 发起 prompt、历史或事件请求
- **THEN** 系统将请求转发到对应 Runtime Session ID，操作成功且不返回交付状态错误

#### Scenario: Permission policy uses the Runtime identifier

- **WHEN** 快速会话读取或修改带有 `sessionID` 的权限策略
- **THEN** 桥接层将该查询标识解析为当前会话的 Runtime Session ID 后再转发

#### Scenario: Identifier outside the current session is rejected

- **WHEN** 桥接请求携带的内部会话标识既不是当前平台会话标识也不是其 Runtime Session ID
- **THEN** 系统拒绝转发并返回稳定的交付状态错误

### Requirement: Session list supports explicit filtering and pagination

系统 SHALL 提供分页会话列表，支持关键字、标签、活动状态和排序筛选；列表 SHALL 返回稳定会话 ID、标题、状态、标签、最近活动时间、消息摘要和分页元数据。

#### Scenario: Filter sessions by tag

- **WHEN** 用户选择一个标签
- **THEN** 中间列表只显示当前用户拥有该标签的活动会话，并保留筛选状态到 URL

#### Scenario: No sessions match

- **WHEN** 关键字或标签筛选没有结果
- **THEN** 页面显示筛选无结果说明和清除筛选入口，不显示全局错误

### Requirement: Users can manage tags without deleting sessions

系统 SHALL 允许用户创建、重命名和删除标签，并允许给会话添加或移除标签；删除标签 SHALL 只解除关联，不删除会话或消息历史。

#### Scenario: Delete a tag

- **WHEN** 用户确认删除标签
- **THEN** 标签及其会话关联被删除，会话和 Runtime 消息保持不变

### Requirement: Sessions support automatic and manual titles

系统 SHALL 创建初始标题“新会话”；首条消息完成后可以生成标题；用户手动重命名后，自动标题 SHALL NOT 覆盖手工标题。

#### Scenario: Rename a session

- **WHEN** 用户提交非空的新标题
- **THEN** 列表、右侧聊天标题和刷新后的详情都显示新标题

#### Scenario: Rename success is reported once after persistence

- **WHEN** 重命名请求成功保存新标题
- **THEN** 用户只收到一条“会话名称已更新”成功提示，且提示出现在接口成功之后

#### Scenario: Rename failure has no false success

- **WHEN** 重命名请求失败
- **THEN** 用户只收到错误提示，不收到“会话名称已更新”成功提示，且可以保留当前会话继续重试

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

### Requirement: Fork creates an independent full copy

系统 SHALL 支持 Fork 活动会话；Fork SHALL 复制完整聊天记录、临时工作区内容和源会话标签，创建新的 Runtime Session、工作区和平台会话元数据；源会话与新会话 SHALL 独立变化。

#### Scenario: Fork succeeds

- **WHEN** 用户确认 Fork 且源会话未归档
- **THEN** 系统返回新会话并进入其聊天页面，新会话包含源会话的聊天历史、标签和工作区副本

#### Scenario: Fork fails

- **WHEN** 工作区复制、Runtime Fork 或元数据保存失败
- **THEN** 系统清理目标副本，源会话保持不变，并返回可重试错误

### Requirement: State-changing operations are idempotent and recoverable

系统 SHALL 对创建和 Fork 使用幂等键；前端 SHALL 在请求期间阻止重复激活，成功后才导航或关闭操作面板，失败时保留上下文并提供重试。

#### Scenario: Repeated create submission

- **WHEN** 同一个幂等键重复提交创建请求
- **THEN** 系统返回同一个会话结果，不创建第二个会话或工作区

### Requirement: Entering a session reconciles personal Skills

系统 SHALL 在用户进入或恢复一个可访问的活动会话时比较当前用户个人 Skill 指纹与会话已同步指纹，并在需要时启动个人 Skill 替换；聊天历史、会话状态和后台任务进度 SHALL 可先恢复，不得因 Skill 对账尚未完成而丢失或隐藏已有会话内容。

#### Scenario: Session entry with unchanged personal Skills
- **WHEN** 用户进入活动会话且两个指纹一致
- **THEN** 页面不重复同步 Skill，聊天会话继续正常加载

#### Scenario: Session entry with updated personal Skills
- **WHEN** 用户进入活动会话且个人 Skill 指纹发生变化
- **THEN** 页面先恢复会话历史和状态，同时显示可恢复的 Skill 同步进行状态；同步成功后更新会话能力，失败后保留历史并提供重试

#### Scenario: Legacy pending workspace is recoverable for personal Skill synchronization
- **WHEN** 快速会话仍保存 `_pending/...` 路径，且按 workspace ID 计算的受控 `_sessions/<workspaceId>` 目录真实存在并不是符号链接
- **THEN** 个人 Skill 同步使用该受控目录完成物化和 Runtime 对账，不因遗留路径记录返回路径越界错误

#### Scenario: Missing managed workspace remains rejected
- **WHEN** 快速会话仍保存 `_pending/...` 路径，但按 workspace ID 计算的受控目录不存在、不可用或是符号链接
- **THEN** 个人 Skill 同步返回稳定的路径边界错误，不接受 `_pending` 或其他任意路径作为物化目标

### Requirement: Session entry exposes recoverable Skill synchronization failure

系统 SHALL 在个人 Skill 同步失败时保留会话和用户当前操作上下文，显示稳定错误和重试入口，不得伪造“已同步”状态或阻止用户查看已持久化聊天内容。

#### Scenario: Synchronization failure can be retried
- **WHEN** Runtime 不可用或个人 Skill 替换失败
- **THEN** 页面显示失败状态，保留会话可重新进入或重试，且下一次尝试仍使用未确认的新指纹

### Requirement: Quick session re-entry uses the user Skill version

系统 SHALL 在快速会话重新进入时使用当前用户个人 Skill 版本判断是否同步；版本相同时 SHALL 快速提供聊天能力，不因重复进入而等待 Runtime；版本不同时 SHALL 在后台执行一次可重试同步。

#### Scenario: Reopen a session without Skill changes
- **WHEN** 用户离开后重新打开会话，且会话版本与当前用户版本一致
- **THEN** 页面复用原会话标识，立即恢复聊天历史和状态，不重复同步

#### Scenario: Reopen after a Skill change
- **WHEN** 用户离开后重新打开会话，且用户版本已递增
- **THEN** 页面先恢复聊天历史和任务状态，再显示同步进行状态；同步失败时仍可查看会话并提供重试

### Requirement: Re-entering a quick session can be explicitly retried

系统 SHALL 让用户对当前已选中的快速会话再次执行恢复，并在恢复失败或超时时保留会话上下文、显示可理解的失败状态和重试入口。

#### Scenario: Select the already active session again
- **WHEN** 用户再次点击当前已选中的活动快速会话
- **THEN** 系统重新加载该会话的历史和运行状态，不创建新的平台会话或 Runtime Session

#### Scenario: Quick session recovery fails
- **WHEN** 历史、状态或聊天运行时恢复失败
- **THEN** 页面保留会话标题和当前选择，显示失败原因及“重试”操作，不显示永久空白聊天区域

### Requirement: Continuing a quick session uses current platform model credentials

系统 SHALL 在活动快速会话发送新的 prompt 前使用当前平台已启用的模型配置同步 Runtime 凭据，并 SHALL 保留原快速会话及其历史；该同步不得因为历史会话工作区路径与当前平台根目录不一致而误拒绝原会话。

#### Scenario: Existing session follows a rotated model key
- **WHEN** 平台模型 Key 已更新且用户向已有快速会话发送新的 prompt
- **THEN** Runtime 使用当前模型配置继续处理该原会话，平台会话 ID、Runtime Session ID 和历史消息均保持不变

#### Scenario: Legacy workspace path does not block model synchronization

- **WHEN** 已有快速会话的历史工作区路径不在当前平台根目录下，但当前会话归属和模型配置有效
- **THEN** 平台仍同步当前模型配置并允许 prompt 继续转发，不移动、删除或改写原会话工作区路径

#### Scenario: Model synchronization fails
- **WHEN** 当前模型不存在、未启用或 Runtime 模型同步失败
- **THEN** 系统返回稳定的可重试错误，不删除或替换原会话，且用户仍可查看已持久化历史
