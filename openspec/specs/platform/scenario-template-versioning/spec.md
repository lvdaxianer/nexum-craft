# platform/scenario-template-versioning Specification

## Purpose

定义平台管理员维护场景模板草稿、审核发布不可变版本，以及查看版本历史和项目可选模板的完整边界。

## Requirements

### Requirement: Template management is platform-admin only

系统 SHALL 只允许当前平台的管理员创建、编辑、审核、发布、启用、停用和逻辑删除场景模板；项目创建者只能读取可用模板选项。

#### Scenario: Reject non-admin mutation

- **WHEN** 非平台管理员调用模板写接口
- **THEN** 系统返回统一的未授权或无权限错误，且不改变模板或版本数据

#### Scenario: List project options

- **WHEN** 项目创建者查询模板选项
- **THEN** 系统只返回当前平台内已审核、已发布、已启用且未逻辑删除的模板及其当前版本

### Requirement: Draft changes do not create versions

系统 SHALL 将模板草稿与已发布版本分离；保存草稿、审核、驳回、启用、停用和下架 SHALL 不创建新的模板版本。

#### Scenario: Save draft after published version

- **WHEN** 管理员编辑已有发布版本的模板并保存
- **THEN** 系统只更新草稿，当前已发布版本仍保持不变

#### Scenario: Cancel publication

- **WHEN** 管理员在发布确认弹窗中取消
- **THEN** 系统不创建版本、不改变发布状态、不改变当前版本指针

### Requirement: Publish creates an immutable version

系统 SHALL 在管理员确认发布且草稿内容相对当前发布版本存在有效变化时创建下一个连续版本；首次发布版本号 SHALL 为 `1`，历史版本 SHALL 不可修改。

#### Scenario: Publish first version

- **WHEN** 审核通过且已启用的模板首次确认发布
- **THEN** 系统在同一事务内创建 `v1` 快照并将其设为当前发布版本

#### Scenario: Publish changed draft

- **WHEN** 已有 `v1` 的模板修改草稿后确认发布
- **THEN** 系统创建 `v2`，`v1` 内容保持不变，项目选项返回 `v2`

#### Scenario: Publish unchanged draft

- **WHEN** 管理员确认发布但草稿内容与当前发布版本摘要相同
- **THEN** 系统不创建重复版本，并返回当前版本

#### Scenario: Concurrent publish

- **WHEN** 两个请求使用同一模板版本并发发布
- **THEN** 只有一个请求创建新版本，另一个请求返回稳定的冲突错误且不产生额外版本

### Requirement: Version history is read-only and inspectable

系统 SHALL 提供模板版本列表和指定版本详情查询，返回模板元数据、Prompt 版本/正文、Skill 版本快照、发布人和发布时间；历史版本查询 SHALL 不允许修改。

#### Scenario: Inspect version detail

- **WHEN** 管理员选择版本历史中的某个版本
- **THEN** 系统返回该版本的完整只读快照

### Requirement: Template deletion preserves project snapshots

系统 SHALL 使用逻辑删除隐藏模板；删除不得删除模板版本和已经写入项目的快照，且已删除模板不得出现在项目创建选项中。

#### Scenario: Delete used template

- **WHEN** 管理员删除已经被项目使用过的模板
- **THEN** 模板从管理列表和项目选项隐藏，已有项目仍可读取创建时的模板版本快照

### Requirement: Deleted template names can be reused

系统 SHALL 只在 `deleted=false` 范围内校验同平台场景模板规范化名称唯一性；逻辑删除的模板必须保留版本和项目快照引用，但不得继续占用名称。

#### Scenario: Recreate a deleted template with the same name

- **WHEN** 管理员逻辑删除场景模板后创建同平台同名场景模板
- **THEN** 新模板创建成功且拥有不同 ID，已删除模板的版本和项目快照仍被保留

#### Scenario: Active template names remain unique

- **WHEN** 管理员创建与同平台未逻辑删除模板规范化名称相同的模板
- **THEN** 系统返回稳定的 `409 CONFLICT`，且不创建重复活动模板
