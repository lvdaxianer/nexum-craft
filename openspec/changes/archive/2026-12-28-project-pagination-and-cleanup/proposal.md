# Proposal

## Why

项目列表当前一次性加载全部未删除项目，随着压测项目增长，页面渲染、网络传输和搜索都会变慢。用户还需要清理一批名称明确的压测项目，但删除必须继续遵守“先归档、再逻辑删除”的现有业务边界。

## What Changes

- 为 `GET /api/v1/projects` 增加服务端分页，默认每页 10 条，并支持项目名称关键字和归档状态筛选。
- 使用统一分页响应返回当前页、页大小、总数和总页数；保留平台管理员与普通用户的项目隔离和稳定排序。
- 项目页面改为按页请求，搜索和归档标签切换时回到第 1 页，刷新时保留已有卡片并显示局部忙碌状态。
- 对筛选结果为空、分页越界、请求失败和快速切换造成的过期响应提供稳定反馈。
- 通过现有归档/删除接口清理当前平台中名称以 `Todo 浏览器压测` 开头的项目；活动项目先归档，已归档项目直接逻辑删除，并完成复查。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/project-list-filtering`: 项目名称筛选和归档状态筛选改为服务端分页查询，并增加分页契约与页码重置行为。

## Impact

- Backend: `ProjectController`、`ProjectManagementService`、`ProjectRepository` 及项目 Controller 测试；对外接口文档 `apis/project-management.md`。
- Frontend: 项目 API、Pinia store、项目列表页及列表测试；保留现有项目卡片和抽屉删除交互。
- Data: 不新增迁移；一次性清理只调用现有接口并保留逻辑删除历史。
