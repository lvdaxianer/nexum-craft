# platform/session-query-boundaries Specification

## Purpose
为会话列表建立稳定的卡片、标签和详情读取边界，避免会话数量增长导致标签关系逐条查询，并让运行时与消息内容只在进入会话上下文时加载。

## Requirements

### Requirement: Session cards contain only list-level data

会话列表 SHALL 返回会话卡片直接展示所需的标题、状态、时间、类型和标签摘要，不得在列表响应中返回运行时状态正文、消息历史或完整上下文。

#### Scenario: Load session cards
- **WHEN** 用户请求会话分页列表
- **THEN** 响应返回卡片字段和分页元数据，标签摘要与会话 ID 正确对应，详情正文保持未加载

#### Scenario: Empty session page
- **WHEN** 合法筛选条件没有会话
- **THEN** 返回成功空页且不执行标签关系、标签实体或运行时资源读取

### Requirement: Session tags are batch assembled

会话列表 SHALL 先读取当前页会话，再按会话 ID 批量读取标签关系和标签实体，并在内存中组装；列表映射循环不得查询标签关系或标签实体。

#### Scenario: Tag query count is independent of session count
- **WHEN** 当前页从 1 个会话增长到多个会话
- **THEN** 会话主体查询、标签关系批量查询和标签实体批量查询次数保持固定，不出现每个会话一次的查询

#### Scenario: Tags respect owner and platform scope
- **WHEN** 标签 ID 在其它平台或其它用户下存在同值资源
- **THEN** 只返回当前平台且属于当前会话所有者可见范围的标签

### Requirement: Session runtime details load on demand

系统 SHALL 在用户进入指定会话或打开会话详情区域后独立读取运行时、消息和工作区上下文；会话列表加载不得提前读取这些详情资源。

#### Scenario: Open a session
- **WHEN** 用户选择一个会话进入会话上下文
- **THEN** 系统按会话 ID 请求运行时和消息所需数据，并将失败限制在当前会话的局部重试状态

#### Scenario: Switching sessions ignores stale detail responses
- **WHEN** 用户快速从会话 A 切换到会话 B 且 A 的详情响应晚于 B 返回
- **THEN** A 的响应不得覆盖 B 的当前详情状态
