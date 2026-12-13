# Proposal

## Why

项目资料编辑器只需要修改名称和描述，但当前保存请求复用了要求完整项目配置的更新契约。对于历史项目或空白探索项目，来源、类型或模型绑定可能为空，导致用户保存合法的名称和描述时收到“参数校验失败”。

## What Changes

- 为项目名称和描述增加独立的部分更新契约，只校验本次编辑涉及的字段。
- 保留现有完整项目配置更新接口及其完整字段校验，不改变创建和配置更新语义。
- 保存成功后继续以服务端返回的项目资料同步抽屉、项目详情缓存和项目列表。
- 增加后端参数、权限/状态、重复名称、配置保留和前端错误恢复的回归测试。
- 补充项目管理 REST API 文档和 OpenSpec 规格。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/project-metadata-editing`: 将资料保存从完整项目更新契约改为专用的名称/描述部分更新契约，同时保持成功同步和失败恢复要求。

## Impact

- Backend：项目管理 Controller、项目资料服务、请求 DTO、领域模型和 Controller/Service 测试。
- Frontend：项目 API 客户端、项目 store、编辑器相关 mock 与测试。
- API 文档：`apis/projects.md` 增加 metadata PATCH 端点。
- Runtime：新增 `PATCH /api/v1/projects/{id}/metadata`，仅修改项目名称和描述，不改变来源、类型或模型绑定。
