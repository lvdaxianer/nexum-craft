# Spec Delta

## ADDED Requirements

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

### Requirement: 授权通知尊重系统通知开关且点击直达原生会话审批

发送授权通知前 SHALL 校验浏览器支持 Notification、`Notification.permission === 'granted'` 且平台既有系统通知开关已启用；授权通知 SHALL 使用固定通知 `tag` 保证操作系统通知中心只保留一张最新卡片。点击通知 SHALL 聚焦浏览器窗口并打开对应会话的现有聊天抽屉（复用平台原生聊天组件与权限审批卡片），或当该会话已在当前完整页展示时聚焦原聊天；不得弹出第二套自制审批输入框。

#### Scenario: 未开启通知权限时不发送系统通知
- **WHEN** 浏览器 `Notification.permission` 不为 `granted` 或用户未开启系统通知开关时调度器触发 flush
- **THEN** 不创建任何系统通知对象，也不报错中断监控轮询

#### Scenario: 点击聚合通知聚焦窗口并打开待授权会话抽屉
- **WHEN** 用户点击一张聚合了若干待授权请求的授权通知，其中首个请求属于会话目标 `targetKey`
- **THEN** 浏览器窗口被 `window.focus()` 聚焦，路由参数 `focusSession` 更新为该 `targetKey` 并展示对应原生聊天抽屉（若当前页已展示该会话则聚焦原聊天而不额外挂载抽屉）
