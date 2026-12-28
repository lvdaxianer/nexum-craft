# Proposal

## Why

上一轮全局查询边界整改已经覆盖多数页面，但工作区版本列表和 diff 摘要仍然先读取完整集合，再在服务内存中分页。工作区 raw 资料列表也会把文件系统扫描结果无界地组装成响应，导致数据规模增长时内存、延迟和请求稳定性不可控。

## What Changes

- 将工作区版本列表改为数据源分页查询，保留创建版本时需要的内部全量查询边界。
- 将 diff 列表改为只组装当前页摘要，继续禁止列表阶段读取文件正文或 Blob。
- 为工作区 raw 资料清单增加稳定排序和明确的扫描上限，超限时返回稳定业务错误；不把临时文件清单误改成数据库分页接口。
- 为上述边界补充后端回归测试、接口文档和查询边界清单，并复核剩余 `List` 查询的用途。

## Capabilities

### New Capabilities

无。本变更补充已有查询边界能力，不引入新的业务能力。

### Modified Capabilities

- `platform/workspace-version-query-boundaries`: 增加工作区版本列表必须在数据源分页、diff 摘要只组装当前页的要求。
- `platform/workspace-material-upload`: 增加 raw 资料清单的稳定排序和扫描上限要求。

## Impact

- 后端：工作区版本 Repository、版本生命周期服务、diff 服务、raw 资料服务及其测试。
- API：`GET /workspaces/{id}/versions`、`GET /workspaces/{id}/diff` 和 `GET /workspaces/{id}/materials` 的查询边界保持兼容，raw 资料超限时新增稳定错误分支。
- 文档：`apis/workspace-management.md` 及查询边界清单。
- 不新增依赖、不变更数据库表结构；版本列表只改变查询执行方式，响应分页字段保持不变。
