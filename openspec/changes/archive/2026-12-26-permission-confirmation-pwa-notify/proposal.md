# Proposal

## Why

平台会话默认开启目标模式，但非目标模式或需确认工具调用仍会进入权限待审批状态。用户切到其他窗口（窗口隐藏）时看不到新出现的 `permission.requested` 授权请求，任务会长时间卡在等待确认。Nexum 1.3.0 已支持 SSE 推送 `permission.requested`、通过 `GET /api/nexum/session/{id}/permission` 补偿查询未决授权，并通过 `POST .../permission/{requestID}/reply` 回复；平台顶栏也已有系统通知开关。现在需要把这些能力接起来：窗口隐藏时通过 PWA 系统通知提醒授权确认，多会话同时请求只发一条聚合通知并做秒级防抖，点击通知回到对应会话抽屉原生审批。

## What Changes

- 新增纯逻辑授权通知调度器：按 `targetKey + requestID` 去重，支持尾部防抖窗口（默认 4 秒）、相邻两条通知最小间隔（默认 8 秒）与单批最长等待上限（默认 15 秒），窗口恢复可见或请求已被处理时抑制过期通知。
- 扩展系统通知投递 `sendPwaSystemNotification`：优先使用页面级 `Notification`（保留点击回调以聚焦窗口并打开目标会话抽屉），在不支持构造器的 PWA 运行时回退到 Service Worker `showNotification`，使用固定 `tag` 保证系统层面也不堆叠多条通知；遵守既有顶栏通知开关与 `granted` 权限。
- 接入现有进度订阅 Hub 事件流（SSE `permission.requested` 与终端事件旁路通知，复用其 `afterSequence` 游标重连与快照对齐）与隐藏态有界补偿轮询（`GET /api/nexum/session/{id}/permission` 核对仍 pending 的请求，移除已解决项、补报错过项）。
- 点击授权通知后聚焦浏览器窗口并打开首个待授权会话的原生聊天抽屉（复用 `focusSession` 参数），由用户在原生审批卡片中确认；不自动替用户发送 `allow_once`。
- 补充中英文文案、单元测试与 Playwright E2E（模拟隐藏窗口、多会话授权同时到达、防抖合并为 1 条通知及点击打开抽屉）。

## Capabilities

### New Capabilities

<!-- None: extends existing parallel-session-focus capability. -->

### Modified Capabilities

- `platform/parallel-session-focus`: 新增隐藏窗口下的授权请求 SSE 订阅、pending 补偿查询、防抖聚合 PWA 通知与点击回到会话原生审批契约。

## Impact

- 前端：新增 `permission-notify-scheduler.ts`、`permission-notification.ts`（网关与补偿控制器）、`permission-notification-view.ts`（或内容格式化与投递封装）及各自单测；修改 `utils/system-notify.ts`、`progress-hub.ts`、`progress-hub-runtime.ts`、`SessionFocusDock.vue`、`constants.ts`、i18n 文案与 `session-focus-dock.spec.ts`。
- 后端与数据库：无需改动（`GET/POST /api/nexum/session/{id}/permission...` 与 SSE 均已命中 Spring 会话级桥接 `SESSION_PATH` 与归属校验）；不新增环境变量。
