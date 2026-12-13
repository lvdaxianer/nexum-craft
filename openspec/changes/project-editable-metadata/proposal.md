# Proposal

## Why

项目详情抽屉当前只能查看名称和描述，用户无法修正创建时的资料，只能重新创建项目或接受错误信息。后端已经提供项目更新契约，因此现在补齐前端编辑入口可以直接复用既有权限、唯一性和数据校验边界。

## What Changes

- 在项目设置中增加项目资料编辑入口。
- 支持编辑项目名称和项目描述，并在保存成功后同步抽屉标题、项目详情缓存和项目列表卡片。
- 保存期间阻止重复提交；失败时保留输入内容并展示可重试错误。
- 已归档项目不展示编辑入口，并继续遵守后端禁止归档项目写操作的规则。
- 补齐真实 API、Mock API、Pinia store 和组件测试覆盖。

## Capabilities

### New Capabilities

- `platform/project-metadata-editing`: 定义活动项目名称与描述的编辑、保存、失败恢复和状态同步行为。

### Modified Capabilities

无。项目更新接口的模型绑定、权限和服务端校验契约保持不变。

## Impact

- 前端项目 API、项目 store、项目详情抽屉和 Mock handler。
- 项目详情抽屉单元测试、项目 store 单元测试及相关 API 行为测试。
- 不新增依赖，不修改后端 API 路由；复用现有 `PUT /api/v1/projects/{id}`。
