# Proposal

## Why

模型广场当前把每种类型限制为一个默认模型，无法支持同类型模型并行配置；新建项目也没有显式保存文本和多模态模型，导致后端无法可靠执行项目级模型选择。与此同时，工作台、项目和工作区页面仍以 fixture 作为初始化数据，刷新或切换页面后不能证明真实持久化链路已经打通。

现在需要把模型选择、项目资源、工作区状态和工作台聚合统一切换到 SQLite 持久化的真实接口，完成从需求文档到部署入口的最小可验证闭环。

## What Changes

- **BREAKING** 移除模型的默认字段、默认设置操作、默认接口和默认模型生命周期保护逻辑。
- 允许同一种模型类型创建多个模型，继续保持模型标识唯一和启停能力。
- **BREAKING** 新建/更新项目必须携带一个 `text-generation` 模型 ID 和一个 `multimodal` 模型 ID。
- 新增项目持久化、查询、更新和删除接口，并在后端校验模型的平台归属、启用状态和类型匹配。
- 新增工作区、任务操作、快照和代码工作台接口，使用 SQLite 保存元数据并使用受控 workspace root 保存文件/中间产物。
- 新增工作台统计、项目摘要和活动记录聚合接口。
- 前端模型页移除默认标签、按钮和复选框；新建项目页增加两类模型的必选选择器。
- 前端工作台、项目、工作区和代码工作台在 HTTP 模式下不再用 fixture 作为运行时初始数据或失败兜底。
- 补充 REST API 文档、迁移、后端和前端测试，以及从页面到持久化接口的验收验证。

## Capabilities

### New Capabilities

- `project-model-binding`: 项目持久化两个必选模型绑定，并校验模型范围、类型和启用状态。
- `workspace-resource-management`: 工作区、任务动作、快照和受控文件资源的持久化管理。
- `workbench-real-api`: 工作台聚合、项目摘要和代码工作台的真实接口读取与写入。

### Modified Capabilities

- `platform/model-management`: 移除默认模型要求，允许同类型多个模型并保留模型生命周期管理。

## Impact

- 后端新增项目、工作区、dashboard 和 coding 模块，以及 Flyway 数据库迁移、JPA 实体、仓储、服务和 Controller。
- 后端模型模块的实体、请求/响应、服务、仓储和 Controller 契约发生 breaking change。
- 前端 marketplace、project、workspace、dashboard 和 coding 模块的类型、store、页面和 API client 发生联动修改。
- `apis/` 增加项目、工作区和工作台模块文档，并更新模型管理文档。
- SQLite 数据库增加项目/工作区/快照等持久化表，并删除模型旧默认字段。
- 不引入新的运行时数据库；现有认证、平台范围、交付状态机和 Nexum bridge 继续复用。
