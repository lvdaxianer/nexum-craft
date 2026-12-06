# Proposal

## Why

工作区的 `references/` 与 `artifacts/` 当前只有工作副本和现有整目录快照，无法在非 Git 项目中可靠地查看任意历史差异、回退到里程碑，或在本地磁盘故障后恢复最近状态。现在需要建立平台级、与 Git 解耦的版本和可恢复存储能力，保证用户对工作区内容的变更可追溯、可比较且可恢复。

## What Changes

- 为 `references/` 与 `artifacts/` 建立基线、手动版本和自动 checkpoint 体系；`git/` 不纳入平台版本。
- 增加按内容 hash 去重的 blob 存储、不可变 manifest、版本元数据、outbox 同步队列与垃圾回收机制。
- 在上传、保存、Agent 任务完成和定时对账时异步持久化工作区内容，并提供同步状态、失败重试和最近同步点信息。
- 增加版本生成、列表、详情、删除、恢复、版本/工作副本 diff、文件内容 diff、同步状态、重试和工作区恢复 API。
- 增加资源面板同步状态、版本时间线、文件级/行级差异、恢复确认和版本淘汰交互。
- 保持现有 `WorkspaceSnapshot` 体系不变；图片并排 diff、项目级版本上限和快照 blob 迁移列为后置项。

## Capabilities

### New Capabilities

- `platform/workspace-versioning`: 受管工作区目录的基线、手动版本、manifest、版本生命周期和差异比较能力。
- `platform/workspace-recovery`: 工作区内容的异步持久化、checkpoint、同步状态、失败重试和磁盘故障恢复能力。

### Modified Capabilities

- 无。现有 `workspace-resource-management` 的工作区资源、快照和平台边界要求继续适用，本变更通过新的版本/恢复资源复用同一访问边界。

## Impact

- 后端 workspace、skill storage、Flyway migration、配置、后台 worker 和 API 文档。
- 前端 workspace 资源抽屉、版本时间线、diff 页面及恢复/淘汰确认交互。
- dinghai file-storage 新增独立 `workspace-versions` bucket；生产环境必须使用与工作区磁盘分离的存储介质。
- 新增版本上限、单 blob 大小、对账间隔、GC 宽限期和同步存储配置。
