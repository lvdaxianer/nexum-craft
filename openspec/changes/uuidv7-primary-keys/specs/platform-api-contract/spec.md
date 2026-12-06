# Spec Delta

## ADDED Requirements

### Requirement: Internal resource identifiers use UUID strings

系统 SHALL 在路径参数、查询参数、请求体、响应体、分页排序和错误详情中以规范 UUID 字符串传递内部资源标识，并拒绝空值、非 UUID 或超出当前平台范围的标识。

#### Scenario: Client sends a valid UUID resource identifier

- **WHEN** 客户端使用合法 UUID 请求项目、工作区、模型或组织资源
- **THEN** 系统按该标识查询并返回资源，响应中的相关 ID 仍为字符串

#### Scenario: Client sends a legacy numeric identifier

- **WHEN** 客户端把旧的正整数 ID 发送到 UUID 资源接口
- **THEN** 系统返回稳定的参数错误，不执行资源读取或写入

#### Scenario: Invalid UUID does not leak resource existence

- **WHEN** 客户端发送格式错误或其它平台的 UUID
- **THEN** 系统返回参数错误或安全的未找到/无权限错误，不暴露内部数据库细节
