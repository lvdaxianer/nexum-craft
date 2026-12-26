# Spec Delta

## ADDED Requirements

### Requirement: 监控接口支持有界最近目标查询参数与独立返回列表

监控接口 `GET /api/v1/session-monitors` SHALL 保持 `page`、`size` 与 `items` 分页排序语义不变，并支持可选 `recentKeys` 查询参数（逗号分隔或重复参数，最多 10 个）；响应 `data` SHALL 新增非空数组 `recentItems`，按规范化后 `recentKeys` 的请求顺序返回经平台与用户归属校验后可访问的监控项。`recentKeys` 传入超过 10 个值时 SHALL 返回 `400` 且不执行状态聚合；不存在、已归档或无权限的目标 key 不得出现在 `recentItems` 中。同一次请求 SHALL 将基础候选与最近候选按稳定键去重后合并执行一次有界并发聚合，同一 Runtime 会话不得被重复拉取状态，且短 TTL 缓存键 SHALL 包含规范化后的 `recentKeys`。

#### Scenario: 按请求顺序返回可访问的 recentItems 且去重聚合
- **WHEN** 调用方请求 `GET /api/v1/session-monitors?size=10&recentKeys=quick:Q2,workspace:W1` 且两个目标均属当前主体可访问范围，其中 `quick:Q2` 也已进入基础候选
- **THEN** 接口返回 `200`，`data.recentItems` 顺序为 `quick:Q2` 后 `workspace:W1`，且 `quick:Q2` 对应 Runtime 会话在本次聚合中只被读取一次状态

#### Scenario: 超过 10 个 recentKeys 返回 400 且不聚合
- **WHEN** 调用方传入 11 个 `recentKeys` 值请求监控接口
- **THEN** 接口返回 `400` 统一错误结构，不触发候选聚合或下游 Runtime 状态调用

#### Scenario: 他人或无权限最近目标被归属过滤排除
- **WHEN** 普通用户请求的 `recentKeys` 包含其他用户私有的快速会话或未授权项目的工作区会话 key
- **THEN** `recentItems` 不包含这些越权 key，其余可访问的合法 `recentKeys` 仍正常返回

### Requirement: 小卡片按进行中与最近打开双分组有界展示并内部滚动

小卡片 SHALL 将展示行分为「进行中」和「最近打开」两个固定分组（非筛选 Tab，均附带组名与组内当前条数）：「进行中」SHALL 仅取状态为 `WAITING_APPROVAL`、`WAITING_QUESTION`、`RUNNING` 的监控项并保持其优先级与时间顺序，最多 5 条；「最近打开」SHALL 按当前用户在本机记录的最近打开时间倒序排列，最多 5 条，且 SHALL 排除 key 已出现在当前「进行中」分组中的会话。两组总行数 SHALL 不超过 10 条，标题栏计数徽章等于两组实际行数之和，两组均为空时小卡片隐藏。小卡片列表容器 SHALL 设置有限最大高度与 `overflow-y: auto` 内部纵向滚动（含可见滚动条样式），并在打开「最近打开」独有会话时正常展示抽屉标题、状态与原生聊天。

#### Scenario: 多量进行中与最近打开同时存在时按 5+5 封顶且去重
- **WHEN** 存在 8 条进行中会话和 7 条最近打开会话，其中前 3 条最近打开会话同时也在进行中前 5 条里
- **THEN** 「进行中」分组恰好显示 5 条，「最近打开」分组显示其余未在「进行中」出现的最近打开会话且最多 5 条，卡片内任意两个会话行的 `key` 不重复且总行数不超过 10

#### Scenario: 超出可视高度在卡片内部滚动
- **WHEN** 两个分组合计展示行数超过列表可视高度（例如合计 9 至 10 行）
- **THEN** 小卡片列表容器的 `scrollHeight` 大于 `clientHeight` 且纵向滚动样式生效，卡片整体外框尺寸不随 10 行内容无限增高

#### Scenario: 点击仅属于最近打开的会话可正常打开抽屉
- **WHEN** 用户点击仅存在于「最近打开」分组、不在主 `items` 列表中的会话行
- **THEN** 系统通过统一条目查找打开该会话的原生聊天抽屉，并展示对应标题与状态
