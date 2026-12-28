# Tasks

## 1. 工作台模块独立加载与批量聚合

- [x] 1.1 **实现工作台三个模块的独立请求状态，并将统计任务读取改为批量查询后内存聚合。** 责任模块：`dashboard-query-and-ui`；负责 `DashboardQueryService`、工作台 Repository、dashboard store、工作台页面/组件及对应测试；允许修改 `backend/src/main/java/com/nexumcraft/platform/dashboard/**`、`backend/src/main/java/com/nexumcraft/platform/workspace/repository/WorkspaceTaskRepository.java`、`backend/src/test/java/com/nexumcraft/platform/dashboard/**`、`frontend/src/modules/dashboard/**`，不得修改其他业务模块、数据库迁移或公共 API transport；依赖：现有三个 dashboard 接口和 `workbench-real-api` 契约；不在范围内：拆分三个统计值接口、合并三个模块接口、改变权限和响应字段。由于前后端改动共享同一 dashboard 行为且需要顺序验证，本任务由主 agent 直接执行，不派发实现子 agent。先为批量任务统计、模块独立加载/局部骨架屏/单模块失败重试编写失败测试并确认 RED；再以一个批量分组查询替换按 workspace 循环查询，保留 `/dashboard/stats` 三字段响应；最后运行 `cd backend && mvn -q -Dtest=DashboardControllerTest test`、`cd frontend && npm run test:unit -- --run src/modules/dashboard`、`cd frontend && npm run typecheck` 和 `cd frontend && npm run build`，确认所有统计、权限、空态、错误、重试和刷新保留内容场景通过。

## Workflow follow-up

- 运行 OpenSpec 严格校验、计划一致性审计、代码审查和 per-task audit。
- 通过审计后标记任务完成，按项目提交规范提交并合并回 `develop`。
- 完成最终验证后归档 OpenSpec change。
