# Proposal

## Why

当前多个详情弹框和抽屉复用页面进入时加载的全量数据，导致用户没有打开弹框也会产生额外请求，并且大数据量下会扩大首屏传输和内存占用。需要统一约束所有业务详情层的读取时机，让用户点击打开后才加载该层所需数据，同时保留尚未实现业务的 mock 能力。

## What Changes

- 项目列表页不再预加载项目弹框所需的全部工作区；项目弹框打开后按项目 ID 加载项目详情和项目工作区。
- 工作区详情弹框打开后按工作区 ID加载最新工作区详情，快照继续在详情层打开后按工作区 ID加载。
- 盘点全站 Dialog、Drawer、Popover 和嵌套详情层，确保已有详情请求只在打开事件或组件挂载后触发，不为纯确认弹层增加打开读取请求。
- 复用现有项目、工作区、Skill 版本接口；补齐前端缺失的详情请求和 mock 路由，尚未实现后端能力的界面继续使用 mock 数据并明确为空状态。
- 为每个有业务数据读取的弹框补充“未打开不请求、打开后请求、失败可重试”的测试，并更新相关接口文档与 OpenSpec。

## Capabilities

### New Capabilities

- `platform/dialog-data-loading`: 统一业务数据弹框和抽屉的打开时懒加载、加载状态、错误恢复和 mock 降级边界。

### Modified Capabilities

无。现有资源和版本接口契约保持不变，本次新增的是前端弹框数据加载时机能力。

## Impact

- 前端项目、工作区、Skill、模型和审计模块的 Dialog/Drawer 组件、Pinia store、API adapter、mock handlers 及单元测试。
- 复用后端已有 `GET /projects/{id}`、`GET /workspaces/{id}`、`GET /workspaces?projectId={id}` 和 `GET /skills/{id}/versions`；不新增重复接口。
- 更新 `apis/project-management.md` 与 `apis/workspace-management.md` 的调用时机说明；新增能力规范和实现设计文档。
