# Proposal

## Why

当前会话监控小卡片只按全局优先级与活跃时间取前 10 条，没有给「最近打开」的会话保留位置：一旦后台运行中的会话较多，用户刚打开过但未在运行的会话会被挤出小卡片；同时后端 `updatedAt` 会被后台事件检查点持续刷新，不能直接代表用户“最近打开”。用户希望小卡片明确分成「进行中」最多 5 条与「最近打开」最多 5 个，总共不超过 10 条并在卡片内部滚动查看。

## What Changes

- 后端 `GET /api/v1/session-monitors` 新增可选 `recentKeys` 查询参数（逗号分隔或重复参数，最多 10 个），响应新增非空数组 `recentItems`，按请求 `recentKeys` 顺序返回经归属校验后的可访问会话监控项；`recentKeys` 超过 10 个返回 `400`。
- 同一次请求把基础候选与最近目标候选按稳定键去重后合并，复用现有有界并发聚合与快照降级逻辑只做一次批量状态拉取，并按查询键隔离短 TTL 缓存。
- 前端在 `localStorage` 按用户 ID 隔离记录真实打开过的会话目标（抽屉 `focusSession`、URL 直达恢复、工作区完整会话页、`/sessions?session=` 快速会话切换），按最近打开时间倒序取前若干键随轮询传给 `recentKeys`。
- 前端小卡片改为「进行中」（`WAITING_APPROVAL`/`WAITING_QUESTION`/`RUNNING`，最多 5 条）与「最近打开」（最多 5 条、排除已在「进行中」显示的 key）两个分组，标题栏计数为两组实际行数之和（不超过 10），列表限制最大高度并提供内部纵向滚动条。

## Capabilities

### New Capabilities

<!-- None: extends existing parallel-session-focus capability. -->

### Modified Capabilities

- `platform/parallel-session-focus`: 补充监控接口 `recentKeys`/`recentItems` 契约与小卡片「进行中 + 最近打开」双分组、5+5 上限、去重与内部滚动规则。

## Impact

- 后端：监控 Controller、Service、CandidateLoader、两个会话仓储、QuerySpec、PageResponse DTO、常量与 `apis/session-management.md` 文档；不改数据库表结构、不新增环境变量、不新增权限点。
- 前端：`session-focus` 模块的常量、类型、`api.ts`、`monitor.store.ts`、新增 `recent-opened.ts` 与分组选择纯函数、小卡片与 Dock 组件、i18n 中英文案、mock handler、单测与 Playwright E2E。
