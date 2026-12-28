# Proposal: query-boundaries-final-audit

## Why

全局查询边界复核发现仍有三类页面/状态接口把不必要的数据一次性读入内存：部门分页为了补子部门关系加载平台全部部门，同步状态为了统计数量加载 scope 全部 outbox，Coding 文件树为了返回目录元数据读取所有文本文件正文。这些实现会让请求成本随历史数据或工作区文件数增长，并且没有遵循“该拆分就拆分、不可拆分则批量查询后内存组装、重内容惰性加载”的约定。

## What Changes

- 部门分页只查询当前页部门，并按当前页父部门主键批量查询子部门，在内存中组装 `children`。
- 同步状态接口使用数据库计数和最近成功记录聚合，不再把 scope 下全部同步条目加载到内存。
- Coding 文件树接口只返回文件/目录元数据；新增单文件读取接口，前端在选中文件时惰性加载正文并缓存，保存接口继续返回保存后的单文件内容。
- 更新组织、工作区 API 文档、工作台契约和查询边界清单，补充回归测试验证没有逐项查询或无界正文读取。

## Capabilities

### New Capabilities

无。本变更补充已有列表和工作台接口的查询边界。

### Modified Capabilities

- `organization`: 部门分页的子部门关系必须使用当前页主键批量查询。
- `workbench-real-api`: Coding 文件树和文件正文分离，正文通过单文件接口按需加载。
- `platform/query-boundaries-audit`: 同步状态使用聚合查询，页面关系使用批量查询，重内容使用惰性加载。

## Impact

- 后端：部门仓储与组织查询服务、同步 outbox 仓储与状态服务、Coding 服务与工作区 Controller。
- 前端：Coding API 和 Pinia store，保持文件树、编辑、保存和刷新行为不变。
- 文档与测试：`apis/organization.md`、`apis/workspace-management.md`、工作台 OpenSpec、查询边界清单及相关后端/前端测试。
- 不新增数据库表，不修改现有数据；新增查询方法和一个只读文件内容接口。
