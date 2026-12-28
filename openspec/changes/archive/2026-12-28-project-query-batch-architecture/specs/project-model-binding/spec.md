# Spec Delta

## MODIFIED Requirements

### Requirement: Project responses expose persisted model selections

系统 SHALL 在项目详情响应中返回两个已持久化的模型 ID 及其可展示摘要；项目卡片列表只返回卡片所需字段，不得要求列表调用方读取或展示模型详情。

#### Scenario: Reload project after creation

- **WHEN** 用户创建项目后重新加载项目详情
- **THEN** 详情响应仍包含创建时选择的两个模型，不使用默认模型替代

#### Scenario: Reload project cards

- **WHEN** 用户创建项目后重新加载项目卡片列表
- **THEN** 卡片响应保持分页和卡片字段稳定，不因模型摘要读取而增加逐项目查询
