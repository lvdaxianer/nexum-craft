# workspace-recovery Specification

## Purpose

为工作区提供独立于本地磁盘的异步持久化和可验证恢复点，使正常文件操作保持低延迟，并在磁盘丢失或存储暂时不可用时能安全恢复到最近同步状态。

## Requirements

### Requirement: Managed file changes are asynchronously persisted

系统 SHALL 对 `references`、`artifacts` 和 `git` 中未被平台默认规则或项目 `.gitignore` 排除的文件创建可重试同步任务；`references/raw/` 上传资料 SHALL 与其它 `references` 内容使用相同的 outbox、checkpoint 和恢复范围；`other/`、工作区根目录和排除目录不得创建 outbox 或 checkpoint 内容。同步任务完成前不得阻塞工作副本的正常读写。

#### Scenario: Uploaded material creates a references sync entry

- **WHEN** 用户成功上传文件到 `references/raw/`
- **THEN** 系统创建该文件的可重试同步任务，并在同步状态中反映 pending 或 syncing

#### Scenario: Save enqueues persistence
- **WHEN** 用户或 Agent 修改受管目录中的文件并完成保存
- **THEN** 系统保留最新工作副本并产生待处理同步任务，任务可被后台 worker 领取

#### Scenario: Reconciliation catches an unrecorded change
- **WHEN** 定时对账发现工作副本与最近 checkpoint 不一致且不存在对应待处理任务
- **THEN** 系统补充同步任务，不覆盖或删除工作副本内容

#### Scenario: Uploaded material is recoverable

- **WHEN** 工作区磁盘内容丢失且 `references/raw/` 文件已进入最近 checkpoint
- **THEN** 系统恢复该文件到 `references/raw/`，不把它恢复到工作区根目录或其它 scope

#### Scenario: Excluded content is not synchronized

- **WHEN** 文件位于 `other/`、工作区根目录或平台/项目排除目录
- **THEN** 系统不为该文件创建 references/artifacts/git 的同步或 checkpoint 条目

#### Scenario: Other content is not persisted
- **WHEN** 用户或 Agent 修改 `other/` 或被排除的 Git 路径
- **THEN** 系统不创建对应的同步任务或 checkpoint 内容

### Requirement: Checkpoints are complete recovery points

系统 SHALL 仅在一个受管目录当前批次的所有文件内容持久化成功后提交新的 checkpoint manifest；同一目录只保留最近 checkpoint 作为恢复点，内容没有变化时不得重复创建 checkpoint。

#### Scenario: Manifest is committed after blobs
- **WHEN** 一个同步批次包含多个文件且所有内容均成功持久化
- **THEN** 系统提交引用完整内容集合的 checkpoint，恢复点不会指向缺失内容

#### Scenario: Failed upload does not publish a checkpoint
- **WHEN** 批次中任一文件内容持久化失败
- **THEN** 系统不发布新的 checkpoint，失败任务保留为可重试状态

### Requirement: Sync state is visible and retryable

系统 SHALL 为每个受管目录提供同步状态、待处理数量、最近成功同步时间和失败数量，并在失败未恢复前持续保持 failed 状态；用户可显式触发该目录的重试。

#### Scenario: Show a failed sync
- **WHEN** 后台同步任务失败
- **THEN** `sync-status` 返回 failed、失败数量和最近成功同步时间，前端可以持续显示失败并提供重试入口

#### Scenario: Retry succeeds
- **WHEN** 用户触发目录同步重试且存储已恢复
- **THEN** 失败任务继续处理，完成后状态回到 synced 并更新最近同步时间

### Requirement: Recovery is atomic and retryable

系统 SHALL 从各受管 scope（包括 `git`）的最近 checkpoint 原子重建工作区；`other/` 和被排除的生成物不属于恢复内容，恢复必须先在临时目录准备全部内容，全部成功后原子切换，任一内容不可用时不得创建半恢复工作区。

#### Scenario: Recover a missing workspace
- **WHEN** 工作区目录缺失或为空且存在最近 checkpoint
- **THEN** 系统从独立存储拉取 checkpoint 的全部内容，原子切换后将工作区标记为 READY 并返回恢复时间

#### Scenario: Storage is unavailable during recovery
- **WHEN** 恢复时任一内容无法从独立存储读取
- **THEN** 系统进入可重试的 RECOVERING failed 状态，保留原有可用目录或空目录，不报告恢复成功

#### Scenario: Recover managed Git code
- **WHEN** Git 工作树目录缺失或为空且存在最近 checkpoint
- **THEN** 系统恢复未被排除的代码文件，并保持 `other/` 内容不受恢复流程管理

### Requirement: Recovery point age is observable

系统 SHALL 向用户展示每个受管目录最近成功同步时间，并使用户能够理解异步同步可能丢失最近 checkpoint 之后的变化；同步间隔和单文件大小限制必须可配置。

#### Scenario: Display the latest sync point
- **WHEN** 用户打开工作区资源面板
- **THEN** 页面显示每个受管目录的最近同步时间和同步状态，并明确说明内容已持久化到独立存储

#### Scenario: Oversized file is excluded explicitly
- **WHEN** 文件超过配置的单 blob 大小上限
- **THEN** 系统不将该文件纳入版本和恢复内容，并在同步状态或文件信息中标识未纳入版本的原因

### Requirement: Persisted content is isolated and garbage-collected

系统 SHALL 使用按平台隔离的内容地址存储，并在版本、checkpoint 和工作区删除释放引用后异步回收无引用内容；回收必须有可配置宽限期，不能删除仍被有效版本引用的内容。

#### Scenario: Identical content is reused
- **WHEN** 多个路径或版本引用相同内容
- **THEN** 系统按内容 hash 复用同一内容对象，并为每个 manifest 保留独立路径引用

#### Scenario: Deleted workspace content is reclaimed later
- **WHEN** 工作区被删除且其版本、checkpoint 和同步记录释放了内容引用
- **THEN** 内容进入带宽限期的 GC 队列，宽限期内仍可避免误删，过期后才允许物理删除
