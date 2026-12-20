# Spec Delta

## ADDED Requirements

### Requirement: Marketplace supports a private personal upload mode

系统 SHALL 在 Skill 广场模块内提供个人上传模式；该模式复用广场的包校验和版本存储规则，但资源只归当前用户个人库使用，上传成功后直接可用且不要求人工审核。

#### Scenario: Personal upload does not enter the review queue
- **WHEN** 用户在 Skill 广场选择个人上传并提交合法 ZIP
- **THEN** 系统创建个人资源并直接返回可用状态，资源不出现在公共待审核队列

#### Scenario: Marketplace upload keeps its review gate
- **WHEN** 管理员使用现有 Skill 广场上传入口提交合法 ZIP
- **THEN** 系统继续创建待审核、停用、下架的广场资源，原审核流程不改变

### Requirement: Marketplace resources can be added to a personal library

系统 SHALL 允许已认证用户将可用的当前平台广场 Skill 加入或移出自己的个人库；该操作 SHALL 不修改广场 Skill 的审核、启用、发布或全局引用状态。

#### Scenario: Adding a marketplace Skill leaves marketplace state unchanged
- **WHEN** 用户把已审核、已启用、已公开的广场 Skill 加入个人库
- **THEN** 个人库新增绑定，广场资源状态保持不变

#### Scenario: Removing a marketplace Skill only removes the personal binding
- **WHEN** 用户从个人库移出一个广场 Skill
- **THEN** 系统删除该用户绑定，不删除广场资源、版本或其他用户绑定
