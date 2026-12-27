# platform/parallel-session-focus Specification

## Purpose
为并行处理多个项目会话与独立快速会话的用户提供跨页面常驻的任务监控入口，使其能随时看到最多 10 个会话的真实进展与待处理状态，点击任意会话即可直接跳转回对应的平台完整会话页继续对话，不重复挂载第二份聊天实例。

## Requirements

### Requirement: 跨来源有界监控集合
系统 SHALL 聚合当前主体可访问的未归档项目工作区会话与未归档独立快速会话，按显式分页参数 `page`（默认 0，最小 0）和 `size`（默认 10，范围 1–10）返回结果；排序 SHALL 依次优先待审批/待提问、运行中、失败、已完成/已取消与空闲，同级按最近活动时间倒序并以稳定键打破平局。

#### Scenario: 两类会话同时进入监控前 10 条
- **WHEN** 当前主体同时拥有正在运行的项目会话、独立快速会话和待审批会话
- **THEN** 监控接口在同一列表中返回两类来源的活动会话，待审批与待提问项排在运行中之前，且 `items.length` 不超过请求的 `size`

#### Scenario: 拒绝超过上限的分页大小
- **WHEN** 调用方请求 `GET /api/v1/session-monitors?size=11`
- **THEN** 接口返回 `400` 和统一错误结构，不执行下游状态聚合

### Requirement: 监控接口认证与资源归属隔离
监控接口 SHALL 要求已认证身份，并允许具备 `menu:sessions` 或 `menu:projects` 任一菜单权限（或平台超级管理员）的调用方访问；返回的工作区会话 SHALL 仅来自未归档且未删除项目的未归档活动绑定（普通用户限本人项目，平台管理员限当前平台），快速会话 SHALL 按现有快速会话列表的归属与管理员规则过滤。

#### Scenario: 仅有项目菜单权限的用户可读取本人项目会话
- **WHEN** 具备 `menu:projects` 但无 `menu:sessions` 的用户请求监控接口
- **THEN** 请求被授权通过，结果包含其本人未归档项目下的工作区会话且不包含其他用户的私有快速会话

#### Scenario: 未命中权限策略或未登录被拒绝
- **WHEN** 未认证请求或既无 `menu:sessions` 也无 `menu:projects` 的请求访问监控接口
- **THEN** 接口分别返回 `401` 或 `403`，不泄露会话标题或状态

### Requirement: 监控项真实状态与下游部分降级
监控项 SHALL 包含稳定键、来源类型、目标标识、标题、状态、简短进展文本、待处理数量、耗时/活动时间和过期标记；系统 SHALL 通过带连接、请求与整体超时且有并发上限的非阻塞下游读取获取 Runtime 状态，并使用有界短 TTL 缓存抑制重复放大。部分下游失败 SHALL 复用最近成功快照并标记过期或跳过无快照候选，不得使整个监控查询失败。

#### Scenario: 单个会话状态拉取超时仍返回其余会话
- **WHEN** 某 1 个候选会话的 Runtime 状态请求超时，其余候选状态正常返回
- **THEN** 接口在整体时间预算内返回 `200`，包含其余有效会话，失败候选若有最近快照则以 `stale=true` 返回

#### Scenario: 高频轮询命中短 TTL 缓存
- **WHEN** 同一用户在短缓存有效期内连续请求相同页参数
- **THEN** 后续请求复用缓存结果且不重复发起下游状态请求

### Requirement: 跨页面常驻精简监控小卡片
小卡片 SHALL 挂载于已认证平台布局并跨路由常驻；存在监控项时默认展开显示最多 10 行会话标题、带文字的状态标签与一句真实进展文本，超出可视高度时内部滚动，无监控项时隐藏。小卡片 SHALL 支持点击标题栏收起/展开并记忆收起状态，不得包含自定义筛选 Tab 或虚假数值百分比。

#### Scenario: 离开聊天页后小卡片仍显示后台会话
- **WHEN** 用户从会话页切换到项目列表页且仍有会话在后台运行
- **THEN** 右下角常驻的小卡片继续显示该会话标题、运行状态与最近进展，切换路由不会清空监控状态

#### Scenario: 手动收起小卡片
- **WHEN** 用户点击小卡片标题栏收起按钮
- **THEN** 小卡片收起为标题细条并记住该偏好，点击后再次展开

### Requirement: 小卡片点击直达完整会话页与旧链接兼容

点击小卡片任一会话行 SHALL 直接通过前端路由跳转到平台已有的完整会话页：项目工作区会话跳转到 `/workspaces/{workspaceId}/session`，独立快速会话跳转到 `/sessions?session={conversationSessionId}`，跳转后 SHALL 不挂载任何右侧会话抽屉、不生成 `focusSession` 查询参数，并 SHALL 复用布局层已有聊天运行时而不创建第二份前台聊天 SSE。若当前完整页面已经展示同一会话目标，点击该行时 SHALL 保持在原页面并聚焦原聊天区域而不重复 push 或挂载第二份聊天实例。对于历史遗留地址栏中的 `focusSession` 参数，系统 SHALL 在路由进入时一次性重定向（`router.replace`）到对应的完整会话地址并移除该参数（非法值仅剔除该参数），不打开任何抽屉。

#### Scenario: 点击项目会话行跳转工作区会话页
- **WHEN** 用户在小卡片点击一个项目工作区会话行
- **THEN** 主页面路由跳转到 `/workspaces/{workspaceId}/session`，页面不渲染右侧抽屉元素、地址栏不含 `focusSession` 参数，并复用已有聊天运行时

#### Scenario: 点击快速会话行跳转独立会话页
- **WHEN** 用户在小卡片点击一个独立快速会话行
- **THEN** 主页面路由跳转到 `/sessions?session={conversationSessionId}` 并展示对应会话，页面不渲染右侧抽屉元素且不创建第二个聊天 SSE

#### Scenario: 点击当前页已展示会话不重复导航或挂载抽屉
- **WHEN** 用户已在 `/sessions?session=X` 页面且点击小卡片中同一个会话行
- **THEN** 地址栏保持当前完整会话路由不新增重复历史项，系统聚焦原聊天且不出现抽屉 DOM 或第二个聊天实例

#### Scenario: 旧 focusSession 链接自动重定向到完整会话地址
- **WHEN** 用户打开带有 `?focusSession=quick:<id>` 或 `?focusSession=workspace:<id>` 的历史链接
- **THEN** 系统通过 `router.replace` 将地址替换为 `/sessions?session=<id>` 或 `/workspaces/<id>/session` 并移除 `focusSession` 参数，不渲染抽屉

### Requirement: 受控进度订阅与刷新防闪烁
监控进度 SHALL 结合定时有界快照轮询与 `nexum-ai` 后台事件订阅：后台运行会话在不超过全局持续 SSE 并发上限（默认 4 条）预算内订阅实时事件，其余由快照轮询更新。页面不可见时暂停定时轮询并在恢复可见时立即刷新；轮询与刷新 SHALL 按稳定键增量合并未变化行引用，失败时保留已有列表并采用不超过 30 秒的指数退避重试，不得清空列表闪屏。

#### Scenario: 轮询进行中列表节点保持不变
- **WHEN** 监控接口响应被人为延迟 1 秒且列表已有 4 行
- **THEN** 原有 4 行 DOM 节点在请求期间与响应合并后均保持挂载且不出现整表骨架屏

#### Scenario: 后台 SSE 订阅不超过并发预算
- **WHEN** 运行中会话数量超过后台持续 SSE 并发预算
- **THEN** 调度器只为预算内目标建立后台实时订阅，其余目标继续由快照轮询更新，全局后台持续 SSE 数不超过预算上限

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

小卡片 SHALL 将展示行分为「进行中」和「最近打开」两个固定分组（非筛选 Tab，均附带组名与组内当前条数）：「进行中」SHALL 仅取状态为 `WAITING_APPROVAL`、`WAITING_QUESTION`、`RUNNING` 的监控项并保持其优先级与时间顺序，最多 5 条；「最近打开」SHALL 按当前用户在本机记录的最近打开时间倒序排列，最多 5 条，且 SHALL 排除 key 已出现在当前「进行中」分组中的会话。两组总行数 SHALL 不超过 10 条，标题栏计数徽章等于两组实际行数之和，两组均为空时小卡片隐藏。小卡片列表容器 SHALL 设置有限最大高度与 `overflow-y: auto` 内部纵向滚动（含可见滚动条样式），点击「最近打开」独有会话时同样直接跳转到对应完整会话页。

#### Scenario: 多量进行中与最近打开同时存在时按 5+5 封顶且去重
- **WHEN** 存在 8 条进行中会话和 7 条最近打开会话，其中前 3 条最近打开会话同时也在进行中前 5 条里
- **THEN** 「进行中」分组恰好显示 5 条，「最近打开」分组显示其余未在「进行中」出现的最近打开会话且最多 5 条，卡片内任意两个会话行的 `key` 不重复且总行数不超过 10

#### Scenario: 超出可视高度在卡片内部滚动
- **WHEN** 两个分组合计展示行数超过列表可视高度（例如合计 9 至 10 行）
- **THEN** 小卡片列表容器的 `scrollHeight` 大于 `clientHeight` 且纵向滚动样式生效，卡片整体外框尺寸不随 10 行内容无限增高

#### Scenario: 点击仅属于最近打开的会话跳转到完整会话页
- **WHEN** 用户点击仅存在于「最近打开」分组、不在主 `items` 列表中的会话行
- **THEN** 系统通过统一条目查找定位目标并跳转主页面到该会话的完整会话路由，页面不挂载抽屉

### Requirement: 授权确认通知在多会话并发时单条聚合与秒级防抖

系统 SHALL 支持订阅会话权限确认请求事件（SSE `permission.requested`），并在浏览器窗口处于隐藏状态时将新出现的待授权请求聚合为 PWA 系统通知。同一目标会话下同一 `requestID` 的请求 SHALL 只通知一次；多个会话或多个请求在同一防抖窗口内到达时 SHALL 合并为 **1 条**通知，不得为每条请求分别弹窗。通知调度 SHALL 同时满足可配置的尾部防抖时长（默认 4 秒）、相邻两次通知的最小间隔（默认 8 秒）与单批最长等待上限（默认 15 秒）。窗口恢复可见或请求已被回复/不再 pending 时 SHALL 取消或移除对应待发送批次项，不得在窗口可见时弹出授权通知。

#### Scenario: 多会话同一窗口内多个授权请求合并为一条通知
- **WHEN** 窗口隐藏时，在 1 秒内从 3 个不同会话收到 4 个不同 `requestID` 的 `permission.requested` 事件
- **THEN** 防抖窗口触发后只调用一次通知发送，通知标题或正文体现待授权总数（4 项或涉及 3 个会话），同一 `requestID` 不重复出现

#### Scenario: 防抖窗口外短时间连续触发受最小间隔约束
- **WHEN** 第一次通知发出后 2 秒内又有新会话发出 `permission.requested`（最小间隔配置为 8 秒）
- **THEN** 第二次通知不会立即发送，而是推迟到满足最小间隔后合并新请求只发一次

#### Scenario: 请求已被处理或窗口恢复可见时不发送过期通知
- **WHEN** 待发送批次中的某请求在防抖触发前已通过补偿查询确认不再 pending，或窗口恢复为可见状态
- **THEN** 已处理的请求从批次移除；窗口可见时批次被抑制清空且不弹出系统通知

### Requirement: 授权请求经 SSE 与 pending 查询双通道可靠获取

系统 SHALL 复用会话事件流（内部重连携带 `afterSequence` 游标）旁路接收 `permission.requested` 事件，并 SHALL 在窗口隐藏期间按有界周期（默认 8 秒、最多 10 个候选会话、单请求超时有界且并发不超过 2）调用 `GET /api/nexum/session/{sessionID}/permission` 补偿查询仍 pending 的授权请求。补偿查询成功返回后 SHALL 按服务端真实 pending 列表对账移除已不存在的请求；补偿查询失败或超时时 SHALL 保留原有待通知批次而不错误清空。系统 SHALL 保持原生审批接口 `POST /api/nexum/session/{sessionID}/permission/{requestID}/reply`（body `{ decision: "allow_once" }`）经 Spring 会话桥接正常转发，不在通知触发时自动替用户发送批准。

#### Scenario: SSE 未覆盖会话由补偿查询发现并上报
- **WHEN** 某目标会话未建立后台 SSE 流，但其通过桥接的 `GET .../permission` 返回 1 条 pending 授权记录（含 `id`、`action`、`resource`），且窗口处于隐藏状态
- **THEN** 补偿周期后该请求进入授权通知调度并按防抖规则发出系统通知

#### Scenario: 补偿接口失败不误清待通知请求
- **WHEN** 某会话已有待通知授权批次，而下一轮 `GET .../permission` 返回 503 或超时
- **THEN** 该会话待通知批次保持不变，调度器按既有防抖计划发送通知

#### Scenario: 原生授权回复接口经桥接可达
- **WHEN** 前端调用原生聊天 adapter 的 `replyPermission` 提交 `sessionID`、`requestID` 与 `decision: "allow_once"`
- **THEN** 请求以 POST 发送到同源桥接下的 `/api/nexum/session/{sessionID}/permission/{requestID}/reply` 且请求体携带 `decision: "allow_once"`

### Requirement: 授权通知尊重系统通知开关且点击直达完整会话审批

发送授权通知前 SHALL 校验浏览器支持 Notification、`Notification.permission === 'granted'` 且平台既有系统通知开关已启用；授权通知 SHALL 使用固定通知 `tag` 保证操作系统通知中心只保留一张最新卡片。点击通知 SHALL 聚焦浏览器窗口并跳转主页面到对应会话的现有完整会话页（或当该会话已在当前完整页展示时聚焦原聊天），不打开右侧抽屉或第二套自制审批输入框。

#### Scenario: 未开启通知权限时不发送系统通知
- **WHEN** 浏览器 `Notification.permission` 不为 `granted` 或用户未开启系统通知开关时调度器触发 flush
- **THEN** 不创建任何系统通知对象，也不报错中断监控轮询

#### Scenario: 点击聚合通知聚焦窗口并跳转待授权完整会话页
- **WHEN** 用户点击一张聚合了若干待授权请求的授权通知，其中首个请求属于会话目标 `targetKey`
- **THEN** 浏览器窗口被 `window.focus()` 聚焦，主页面路由跳转到该目标对应的 `/workspaces/{id}/session` 或 `/sessions?session=<id>` 完整会话地址（若当前页已展示该会话则聚焦原聊天），且不出现抽屉
