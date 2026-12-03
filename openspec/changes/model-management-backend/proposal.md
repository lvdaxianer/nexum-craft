# Proposal

## Why

模型广场目前只有前端 Mock 数据，刷新页面或更换实例后模型配置会丢失，项目和 Agent 也无法读取真实的默认模型。现在需要把已经完成的页面闭环落到平台级 Spring Boot API 和数据库中，保证模型配置可持久化、可审计并能被后续 Agent 能力复用。

## What Changes

- 新增平台级模型配置表、Flyway migration、JPA 实体和仓储。
- 新增模型列表、创建、编辑、删除、启停和设置默认模型 API。
- 服务端校验模型类型、标识、上下文长度和默认模型状态。
- 保证同一平台、同一模型类型最多一个默认模型，并保护默认模型不被直接停用或删除。
- 接入现有登录认证、平台权限和审计日志机制。
- 将 Vue 模型广场从 Pinia Mock 切换为真实 API，同时保留 Mock 模式用于独立前端开发。
- 新增模型管理 REST API 文档和前后端联调测试。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/model-management`: 为现有模型目录补充真实持久化、服务端 API、权限和审计要求。

## Impact

- Backend: `model` domain、repository、service、web、Flyway migration、测试。
- Frontend: marketplace model API、Pinia store、页面请求状态和测试。
- API docs: `apis/model-management.md`。
- Runtime: 继续使用平台配置中的 `nexum.platform-id`；不新增或暴露公司统一 Key 配置。
