# Spec Delta

## MODIFIED Requirements

### Requirement: 审计筛选查询保持分页和平台边界

审计日志分页接口 MUST 对日志类型、关键字、结果、页码和页大小执行既有筛选与边界规则，并始终限制在当前认证平台内；响应 MUST 返回后端提供的中文动作、对象和日志类型字段。

#### Scenario: Query login and operation tabs separately

- **WHEN** 管理员分别以 `type=LOGIN` 或 `type=OPERATION` 查询审计日志
- **THEN** 系统只返回对应日志类型，并保留平台隔离、筛选和稳定分页

#### Scenario: History remains readable

- **WHEN** 查询历史记录中缺少新增展示字段
- **THEN** 系统使用后端动作/对象目录回退中文语义，不把英文编码作为唯一用户展示值

#### Scenario: 使用关键字和结果筛选

- **WHEN** 管理员提交关键字、结果编码和合法分页参数
- **THEN** 系统只返回同时满足筛选条件且属于当前平台的审计记录

#### Scenario: 请求超出页大小上限

- **WHEN** 管理员提交超过接口上限的页大小
- **THEN** 系统按既有接口契约拒绝或限制该请求，不执行无界查询
