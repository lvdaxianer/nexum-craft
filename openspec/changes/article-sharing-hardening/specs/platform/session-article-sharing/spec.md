## MODIFIED Requirements

### Requirement: Publication is idempotent and snapshot-based

同一会话、同一路径和同一文件内容摘要的重复发布请求 SHALL 可安全重试并返回同一有效共享结果；文件内容变化后，即使路径和幂等键相同，也 SHALL 不复用内容已变化前的旧快照。

#### Scenario: Retried publish reuses the result
- **WHEN** 同一发布请求因网络重试再次到达且请求幂等标识相同
- **THEN** 系统返回原共享记录和公开地址，不创建第二条等价记录

#### Scenario: File changes after publishing
- **WHEN** 工作区文件在发布后被修改
- **THEN** 已有公开地址仍展示原发布快照，只有新的显式分享请求才创建或更新新的快照

#### Scenario: Same-content retry reuses the result
- **WHEN** 同一发布请求因网络重试再次到达且请求幂等标识、路径和文件内容摘要均相同
- **THEN** 系统返回原共享记录和公开地址，不创建第二条等价记录

#### Scenario: Changed content creates a new snapshot
- **WHEN** 同一会话中的同一路径在首次发布后被修改，并再次发起明确分享请求
- **THEN** 系统创建并返回包含新正文快照的新共享记录，不返回旧正文地址作为本次结果

## ADDED Requirements

### Requirement: Shared address actions preserve context while refreshing

共享地址抽屉在已有记录刷新或翻页期间 SHALL 保留当前列表和行标识，仅显示局部进行中状态；失败时 SHALL 保留当前列表并提供重试入口。

#### Scenario: Existing rows remain visible during refresh
- **WHEN** 用户在已加载共享列表后触发刷新或翻页，且请求尚未完成
- **THEN** 已有共享记录行继续显示，刷新状态不替换整个列表

### Requirement: Shared records provide direct preview access

共享抽屉 SHALL 为有效共享记录提供直接打开在线预览的安全链接；已撤销或已过期记录 SHALL 不提供可用预览入口。

#### Scenario: User opens an active preview
- **WHEN** 用户点击有效共享记录的预览操作
- **THEN** 系统在新标签页打开该记录的真实公开预览地址，并使用安全的外部窗口隔离属性
