# Spec Delta

## MODIFIED Requirements

### Requirement: Prompt resources are versioned and review-gated

系统 SHALL 为每个 Prompt 保留不可变版本，并允许调用方读取这些版本的历史摘要与正文详情；创建或编辑产生待审核、停用、下架状态，只有审核通过的当前版本才能启用和公开发布。

#### Scenario: Create a pending prompt

- **WHEN** 用户提交合法名称、描述、标签和正文
- **THEN** 系统创建 `PENDING/OFFLINE/enabled=false` 的资源及版本 1

#### Scenario: Reject publication before review

- **WHEN** 调用方尝试公开发布尚未审核的 Prompt
- **THEN** 系统返回 `409 PROMPT_REVIEW_REQUIRED` 并保持资源状态不变

#### Scenario: Read immutable version history

- **WHEN** 管理员打开一个未删除 Prompt 的版本历史并选择某个版本
- **THEN** 系统展示该版本的只读正文与审计信息，且后续资源修改不会改变该版本正文
