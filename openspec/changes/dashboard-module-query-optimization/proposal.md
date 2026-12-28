# Proposal

## Why

工作台虽然已经拆成统计、最近项目和最近动态三个接口，但页面状态仍由一个全局加载流程管理；同时统计接口会按工作区循环查询任务，产生串行的 N+1 数据库访问。需要让三个页面模块分别加载，并让每个模块在自己的接口内批量读取数据后再在内存中聚合，降低首屏等待和数据库往返次数。

## What Changes

- 保留 `/dashboard/stats`、`/dashboard/projects`、`/dashboard/activities` 三个模块接口及响应契约。
- 让前端三个模块分别发起自己的请求，分别管理加载、空数据、错误和重试状态，并分别显示骨架屏。
- 将统计模块的任务读取改为批量查询，禁止按工作区逐个查询 `workspace_tasks`；批量结果在内存中聚合为三个统计值。
- 保持项目模块批量读取项目和工作区后按 `projectId` 内存聚合工作区数量。
- 保持现有数据权限、运行任务状态定义、真实 API 数据源和成功响应结构不变。

## Capabilities

### New Capabilities

- 无。本次变更优化现有工作台能力，不引入新的业务能力。

### Modified Capabilities

- `workbench-real-api`: 工作台三个真实 API 模块需要独立加载并处理各自的加载、空数据、错误和重试状态；统计与项目聚合查询需要批量读取后内存聚合。

## Impact

- 后端影响 `DashboardQueryService`、工作台相关 Repository 和工作台 Controller 测试；不新增表、不修改接口路径和 JSON 响应结构。
- 前端影响 dashboard API/store/page 及三个展示模块和测试；HTTP 模式仍只展示接口返回数据，Mock 测试继续使用现有 transport。
- 数据库查询从逐工作区任务读取调整为有界批量查询，需保持 PostgreSQL/SQLite 测试配置兼容。
