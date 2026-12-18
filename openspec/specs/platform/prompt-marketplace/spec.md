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

系统 SHALL 只向已认证用户的项目创建选项返回当前平台内 `APPROVED + PUBLIC + enabled + deleted=false` 的 Prompt，并包含当前版本正文；该读取能力 SHALL 不要求 Prompt 管理权限，创建/编辑/审核/发布等写操作仍按现有权限规则执行。

#### Scenario: List usable prompt options

- **WHEN** 用户读取 Prompt 选项
- **THEN** 已发布资源包含正文，待审核、下架、停用或删除资源不出现在选项中

#### Scenario: List usable prompt options as an ordinary user

- **WHEN** 普通用户读取 Prompt 选项
- **THEN** 已发布且可用资源正常返回，待审核、下架、停用或删除资源不出现在选项中，接口不返回无权限错误

#### Scenario: List usable prompt options as an administrator

- **WHEN** 管理员读取 Prompt 选项
- **THEN** 响应仍只返回项目创建可用的已发布资源，不因管理员身份扩大选项范围

#### Scenario: Unauthorized prompt management remains denied

- **WHEN** 普通用户调用 Prompt 编辑、审核或发布接口
- **THEN** 服务端返回 `403` 且不改变 Prompt 状态

### Requirement: Deleted prompt names can be reused

系统 SHALL 只在 `deleted=false` 范围内校验同平台 Prompt 规范化名称唯一性；逻辑删除的 Prompt 必须保留历史版本和审计数据，但不得继续占用名称。

#### Scenario: Recreate a deleted prompt with the same name

- **WHEN** 用户逻辑删除 Prompt 后创建同平台同名 Prompt
- **THEN** 新 Prompt 创建成功且拥有不同 ID，已删除 Prompt 的历史版本仍被保留

#### Scenario: Active prompt names remain unique

- **WHEN** 用户创建与同平台未逻辑删除 Prompt 规范化名称相同的 Prompt
- **THEN** 系统返回稳定的 `409 CONFLICT`，且不创建重复活动 Prompt
