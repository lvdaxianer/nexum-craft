# platform/prompt-marketplace Specification

## Purpose

定义 Prompt 资源从创建、不可变版本、审核、启用、公开发布到新建项目选项查询的完整业务边界，确保跨平台数据隔离、状态门禁、版本快照和调用方契约保持稳定。

## Requirements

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

### Requirement: Prompt options expose only usable public resources

系统 SHALL 只向项目创建选项返回当前平台内 `APPROVED + PUBLIC + enabled + deleted=false` 的 Prompt，并包含当前版本正文。

#### Scenario: List usable prompt options

- **WHEN** 用户读取 Prompt 选项
- **THEN** 已发布资源包含正文，待审核、下架、停用或删除资源不出现在选项中
