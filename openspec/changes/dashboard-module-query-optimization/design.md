# Design

## Context

当前工作台已经提供 `/dashboard/stats`、`/dashboard/projects` 和 `/dashboard/activities` 三个后端接口，但前端通过一个全局 `loadDashboard` 流程维护三个模块的状态。后端统计服务会先读取工作区，再为每个工作区调用一次 `workspace_tasks` 查询，形成 N+1 访问。详细行为要求见 `specs/workbench-real-api/spec.md`。

## Goals / Non-Goals

**Goals:**

- 保持三个工作台模块各自对应一个接口，模块可以独立加载、失败和重试。
- 保持 `/dashboard/stats` 一次返回三个统计值。
- 统计任务查询改为一次批量查询，结果在服务层内存聚合，消除按工作区循环查库。
- 首次加载显示局部骨架屏；刷新期间保留已有模块内容。
- 保持现有权限范围、响应结构、Mock transport 和真实 API 行为。

**Non-Goals:**

- 不把三个统计卡片拆成三个 HTTP 接口。
- 不合并三个工作台模块的接口。
- 不新增数据库表、迁移或改变分页接口契约。
- 不重做项目列表和活动日志的业务筛选规则。

## Decisions

### 1. 保留三个模块接口边界

继续使用 `/dashboard/stats`、`/dashboard/projects` 和 `/dashboard/activities`。前端 store 暴露 `loadStats`、`loadProjects`、`loadActivities` 三个独立动作；页面启动时分别触发，不用一个 Promise 聚合结果来决定三个区域是否可见。

选择该方案是因为接口边界已经与页面三个区域一致，且不需要扩大 API 变更面。把统计卡片进一步拆成三个接口会增加网络请求和契约维护成本。

### 2. 统计任务使用批量分组查询

统计服务先解析当前用户可见的工作区 ID 集合，再通过一个 Repository 查询批量读取这些工作区中 `QUEUED`/`PROCESSING` 任务的分组计数；服务层把分组结果求和，并与项目数、工作区数一起构造现有 `DashboardStatsResponse`。

空工作区集合直接得到零任务数，不执行空 `IN` 查询。查询仍使用平台 ID 和当前用户可见范围，不能因为性能优化扩大数据权限。

选择批量分组查询而不是并发执行多个单工作区查询，是因为它消除了 N+1 查询和额外数据库连接压力；不使用单一跨表大 SQL，以保持 Repository 映射清晰并兼容现有 SQLite/PostgreSQL 测试配置。

### 3. 模块状态独立且刷新不闪烁

dashboard store 为 stats、projects、activities 分别保存数据、loading、error 和请求序列。首次请求且模块没有数据时显示该模块骨架屏；已有数据刷新时继续挂载原内容，只在对应模块显示刷新中的状态。单模块失败只展示该模块的错误和重试入口。

### 4. 验证以行为和查询边界为主

后端测试覆盖批量任务统计、空集合、权限范围和状态过滤；前端测试覆盖三个模块独立加载、局部骨架屏、局部失败重试和刷新期间保留内容。现有 API 契约测试继续验证三个统计字段和三个接口路径。

## Risks / Trade-offs

- [批量查询的 `IN` 参数可能为空] → 服务在无可见工作区时直接返回零任务数，不调用 Repository。
- [批量查询可能错误扩大普通用户范围] → 查询继续携带 `platformId`，工作区 ID 来源必须来自现有 `visibleWorkspaces(actor)`。
- [模块拆分后请求响应顺序不固定] → 每个模块使用独立请求序列，只允许最新响应写入自己的状态。
- [刷新期间骨架屏导致内容闪烁] → 仅首次无数据时显示骨架屏，刷新期间保留已有项目/动态节点。
- [SQLite/PostgreSQL 查询语法差异] → 优先使用现有 Spring Data JPQL/派生查询能力，并通过后端 dashboard 集成测试验证。

## Migration Plan

1. 先增加失败测试，证明统计任务查询必须批量且前端模块状态可以独立变化。
2. 实现 Repository 批量查询和 dashboard store 模块动作。
3. 更新页面局部骨架屏、错误和重试渲染。
4. 运行后端 dashboard 测试、前端 dashboard 测试、前端类型检查和生产构建。
5. 不需要数据库迁移；若回滚，恢复 dashboard 服务、store 和页面的上一版本即可。
