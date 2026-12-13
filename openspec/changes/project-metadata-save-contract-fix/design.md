# Design

## Context

项目创建和完整配置更新使用 `ProjectRequest`，其中来源、类型以及两个模型绑定均为必填字段。项目资料编辑器只改变名称和描述，却把详情中的这些字段重新拼回完整请求；历史数据中的空来源因此在真实 HTTP 模式下触发统一的参数校验错误。

## Decision

新增 `PATCH /api/v1/projects/{id}/metadata`，请求体仅包含 `name` 和 `description`。Controller 使用独立 DTO 做边界校验，Service 在同一项目作用域内执行认证、可写状态、名称唯一性和字段规范化，然后只更新项目资料并返回完整 `ProjectResponse`。原 `PUT /projects/{id}` 保持完整更新契约不变。

前端 API 和 project store 改用 metadata PATCH，不再从项目详情中拼装来源、类型和模型 ID。mock HTTP handler 与真实 API 使用相同路径和保存语义，确保测试覆盖真实请求形状。

## Reliability and Safety

- 更新操作沿用项目的认证、平台作用域和归档只读边界。
- Service 使用事务边界，并复用现有唯一名称和审计机制；重复相同资料请求保持幂等。
- 服务端错误继续通过现有稳定错误包返回，不向客户端暴露异常细节。
- 请求失败时前端保留编辑草稿和编辑状态，成功时只接受服务端响应同步状态。
- 新端点文档放入现有项目模块文档，并列出请求字段、成功/失败响应和 curl 示例。

## Verification

- 先为后端 PATCH 行为、配置保留和无效输入编写失败测试。
- 为前端 API/store 编写失败测试，验证方法、路径和请求体不包含配置字段。
- 运行后端聚焦测试、前端聚焦测试，再运行后端完整测试、前端类型检查、构建、全量测试和 OpenSpec 校验。
