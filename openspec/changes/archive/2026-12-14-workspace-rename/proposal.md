# Proposal

## Why

工作区名称当前只能在创建时确定，用户无法从工作区会话或项目入口修正名称，导致克隆后的工作区难以区分。需要提供一个独立的重命名接口，让名称变更由服务端统一校验并同步到所有工作区展示位置。

## What Changes

- 新增 `PATCH /api/v1/workspaces/{id}/name`，只负责修改工作区名称。
- 服务端校验名称非空、长度和项目内唯一性，并复用现有平台与访问边界校验。
- 前端在工作区标签的右键菜单中提供“重命名”，使用带加载、错误恢复和取消能力的弹窗提交。
- 成功后只更新对应工作区的名称，项目抽屉、会话标签和当前会话标题保持一致。
- 为真实 API、Mock API、后端和前端交互补充测试与接口文档。

## Capabilities

### New Capabilities

### Modified Capabilities

- `workspace-resource-management`: 工作区资源增加受权限和项目范围约束的名称修改能力。

## Impact

- 后端工作区 Controller、请求模型、领域对象、服务和仓储查询。
- 前端工作区 API、Pinia store、右键菜单、重命名弹窗和会话工作台。
- Mock API、后端 Controller 测试、前端组件/store/API 测试。
- `apis/workspaces.md` 工作区模块接口文档。
