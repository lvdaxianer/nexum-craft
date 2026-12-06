# Proposal

## Why

项目列表缺少按名称快速定位项目的能力，项目数量增加后用户只能依赖浏览卡片或归档标签。需要将关键字筛选状态放入 URL，使筛选结果可刷新、复制和恢复。

## What Changes

- 在项目列表工具栏增加项目名称关键字输入。
- 使用 `/projects?like=<keyword>` 表示当前关键字筛选状态，并在页面刷新或打开链接时恢复。
- 仅对项目名称执行不区分大小写的包含匹配，并与进行中/已归档标签叠加。
- 关键字为空时移除 `like` 参数；无匹配结果时提供明确空状态和清除入口。
- 保持现有一次性项目列表加载方式，不修改后端 API、分页或项目数据结构。

## Capabilities

### New Capabilities

- `platform/project-list-filtering`: 项目列表按名称关键字筛选，并将筛选状态同步到 URL。

### Modified Capabilities

- 无。

## Impact

- 前端项目列表页及其单元测试。
- OpenSpec 新增项目列表筛选能力规范。
- 不新增依赖，不修改后端接口或外部 API 契约。
