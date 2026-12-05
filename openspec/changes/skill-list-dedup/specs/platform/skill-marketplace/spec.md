# Spec Delta

## MODIFIED Requirements

### Requirement: Skill listing is separated by review state

系统 SHALL 提供有界分页的逻辑 Skill 列表查询，并支持按待审核、已审核、启用状态和发布状态筛选；每个逻辑 Skill 在每个列表中最多出现一次，版本差异通过版本历史访问。

#### Scenario: Reviewed tab returns one card per logical Skill

- **WHEN** 一个逻辑 Skill 存在多个已审核版本且调用方查询已审核列表
- **THEN** 响应只返回一条该逻辑 Skill 记录，优先代表当前版本，且分页 `total` 按逻辑 Skill 数量计算

#### Scenario: Pending tab returns one latest pending record per logical Skill

- **WHEN** 一个逻辑 Skill 存在多个待审核版本且调用方查询待审核列表
- **THEN** 响应只返回一条该逻辑 Skill 记录，代表版本号最大的待审核版本，较早版本仍可从版本历史查询

#### Scenario: Pending update does not replace the reviewed card

- **WHEN** 一个逻辑 Skill 的当前版本已审核通过，同时存在新的待审核版本
- **THEN** 已审核列表仍展示当前版本，待审核列表单独展示该逻辑 Skill 的最新待审核版本，两个列表都不会产生重复卡片

#### Scenario: Pending tab only returns pending resources

- **WHEN** 调用方查询待审核列表
- **THEN** 响应不包含已通过或已驳回版本，并返回稳定分页信息和版本号

#### Scenario: Reviewed tab exposes rejection reason

- **WHEN** 调用方查询已审核列表且代表版本曾被驳回
- **THEN** 响应包含驳回状态、审核人、审核时间和安全的驳回原因
