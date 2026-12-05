# platform/skill-versioning Specification

## Purpose

为 Skill 广场提供可追踪、不可覆盖的版本集合，使管理员能够审核和选择一个明确版本作为当前版本，同时让已经复制到独立会话的 Skill 快照继续保持原版本不变。

## Requirements

### Requirement: Skill uploads create immutable versions

系统 SHALL 将每次成功上传保存为同一逻辑 Skill 下的递增版本，并独立保留该版本的 ZIP、SHA-256、名称、描述和创建信息；成功上传不得删除或修改历史版本文件。

#### Scenario: Uploading the same Skill creates the next version

- **WHEN** 管理员上传与现有 Skill 规范化名称相同但内容不同的合法 ZIP
- **THEN** 系统创建下一个递增版本并将其置为待审核，原版本的文件、审核结果和当前启用/发布状态保持不变

#### Scenario: Duplicate content is rejected

- **WHEN** 管理员上传与该逻辑 Skill 已保存版本 SHA-256 相同的 ZIP
- **THEN** 系统返回稳定冲突错误，不创建重复版本且不改变已有版本

#### Scenario: Legacy resource is migrated as version one

- **WHEN** 系统升级包含已有 Skill 资源的数据
- **THEN** 每个未删除资源都能按版本 1 被查询和下载，原对象文件仍可读取

### Requirement: Version review is independent from the current version

系统 SHALL 对每个版本单独保存审核状态；新版本待审核或被驳回时，不得改变当前版本的可用状态，只有审核通过的版本才能被选择为当前版本。

#### Scenario: Pending update does not interrupt the active version

- **WHEN** 已启用的 v1 Skill 收到 v2 上传且 v2 尚未审核
- **THEN** v1 继续作为当前可用版本，v2 只出现在待审核版本列表中

#### Scenario: Rejected update remains unavailable

- **WHEN** 管理员驳回一个非当前版本
- **THEN** 该版本记录驳回原因并不可被切换为当前版本，当前版本状态不变

### Requirement: Approved versions can be explicitly selected

系统 SHALL 允许管理员将任意审核通过版本显式设置为当前版本，并拒绝选择待审核或已驳回版本；切换不会修改版本号或版本文件。

#### Scenario: Switch current version after approval

- **WHEN** 管理员选择已审核通过的 v2 作为当前版本
- **THEN** 后续默认 Skill 查询和下载指向 v2，且 v1 仍可通过版本历史访问

#### Scenario: Unreviewed version cannot become current

- **WHEN** 管理员尝试将待审核或驳回版本设置为当前版本
- **THEN** 系统返回稳定业务拒绝错误，当前版本指针不变

### Requirement: Exact version access is available

系统 SHALL 提供版本历史查询和指定版本下载；未指定版本的兼容下载接口 SHALL 返回当前版本，版本响应 SHALL 暴露版本号和 SHA-256 以便调用方记录快照。

#### Scenario: Download an exact version

- **WHEN** 调用方请求一个存在的 Skill 版本下载
- **THEN** 系统返回该版本保存的 ZIP 内容及对应媒体类型和长度，而不是当前版本内容

#### Scenario: Session copy can record a stable snapshot

- **WHEN** 新会话复制 Skill
- **THEN** 调用方可以使用选定版本号和 SHA-256 保存快照标识，后续当前版本切换不会改变该快照指向
