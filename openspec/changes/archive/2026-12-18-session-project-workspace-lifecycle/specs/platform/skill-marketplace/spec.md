# Spec Delta

## ADDED Requirements

### Requirement: Ordinary users can read usable public Skill options

系统 SHALL 向已认证普通用户提供当前平台内已审核、已启用、已公开且未删除的 Skill 选项；普通用户 SHALL 不能通过该读取入口看到待审核、下架、停用或删除资源，Skill 管理写接口仍 SHALL 执行管理员权限校验。

#### Scenario: List usable Skills for project creation

- **WHEN** 普通用户打开项目创建页并读取 Skill 选项
- **THEN** 可用公共 Skill 正常返回，接口不返回无权限错误，隐藏不可用资源

#### Scenario: Ordinary user cannot publish a Skill

- **WHEN** 普通用户调用 Skill 审核、启用、发布、下线或删除接口
- **THEN** 服务端返回 `403` 且不改变资源、版本或发布状态
