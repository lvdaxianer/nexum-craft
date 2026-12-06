# Design

## Context

See `proposal.md` for the motivation and user-visible scope. 当前工作区已经通过 `PlatformRootService` 与 `WorkspacePathBoundary` 管理本地目录，通过 `WorkspaceTerminalService` 和 `CodingWorkspaceService` 修改文件，并通过 `SkillFileStorage` / `DinghaiSkillFileStorage` 复用 dinghai file-storage。现有 `WorkspaceSnapshot` 是整目录复制快照，本变更不替换它。

约束包括：版本能力必须不依赖 Git；跨平台访问必须复用当前 workspace access policy；API 必须使用项目统一响应契约；文件写入与远端持久化不能同步阻塞；恢复不得暴露物理路径或留下半成品目录。

## Goals / Non-Goals

**Goals:**

- 为 `references` 和 `artifacts` 建立独立的 baseline/manual/checkpoint manifest 体系。
- 让 blob 以内容 hash 寻址并跨版本、跨路径去重，同时保证 manifest 不可变。
- 通过 outbox、后台 worker、定时对账和最新 checkpoint 提供秒级 RPO 的可恢复存储。
- 提供版本生命周期、分页 manifest、文件级/文本行级 diff、恢复和同步状态 API。
- 让前端常驻展示同步状态、版本数量、变化范围和恢复风险。
- 保证每个公开 API 都执行 platform/workspace/scope 边界校验，并覆盖模块 API 文档。

**Non-Goals:**

- 不版本化 `git/`，不与 Git objects 或工作树建立同步关系。
- 不做多人实时协同、冲突合并、rename 检测或图片并排 diff。
- 不迁移现有 `WorkspaceSnapshot` 的物理实现。
- 不把 checkpoint 暴露为用户可管理的 v 序列。

## Decisions

### 1. 用不可变 manifest + hash blob，而不是复制目录或增量链

每个 baseline/manual/checkpoint 都保存完整的 `path -> blob_hash,size` manifest；文件内容放在 `WorkspaceBlobStore` 端口后，由 dinghai file-storage 的独立 `workspace-versions` bucket 承载。blob key 为 `platformId/hash[0:2]/hash[2:4]/hash`，存储后不可修改。

这样版本比较只需比较两个 manifest，恢复可验证每个引用，且相同内容天然去重。相比继续复制目录或维护增量链，这个方案不会因为中间版本损坏而让后续恢复链断裂。`WorkspaceBlobStore` 保持 `store/open/delete/exists` 最小接口，便于 local provider 和对象存储 provider 共用测试。

### 2. 元数据、引用和 outbox 分离

使用四张表：

- `workspace_version`：scope、kind、version_no、manifest_hash、创建人和统计信息；`version_no` 使用 PostgreSQL 部分唯一索引保证同一 workspace/scope 下非空编号唯一。
- `version_file`：不可变 manifest 条目，主键为 `(version_id,path)`。
- `blob_object`：平台隔离的 blob 索引和仅针对已提交 manifest 的引用计数。
- `workspace_sync_entry`：文件变更 outbox，记录 upsert/delete、状态和重试信息。

blob 上传成功不立即视为 manifest 引用。只有 manifest 与其 `version_file` 在同一事务提交时才增加引用；淘汰版本或替换 checkpoint 时先事务性减少旧引用，再由 GC 处理宽限期已过且引用为零的对象，避免 checkpoint 上传过程中的临时对象被错误计数。

### 3. 工作副本优先，outbox 最终一致

文件操作继续先写本地工作副本，成功后写 outbox。后台 worker 以受控批次领取 pending/过期 uploading entry，先计算 hash、幂等上传 blob，再完成 entry。worker 崩溃重启时将超时 uploading 重新置为 pending；定时对账扫描受管目录与最新 checkpoint manifest，补齐漏记变更。

每个 scope 的 manifest 提交使用 workspace 行锁串行化：worker、手动生成版本、恢复后的 checkpoint 不能同时发布同一 scope 的 manifest。这样不依赖仅存在于单 JVM 的锁，并且可在 H2 测试中复用相同的仓储事务模式。

### 4. checkpoint 与 manual 版本共用 manifest builder，但保留不同生命周期

基线在 scope 首次访问时创建；manual 版本由 API 同步生成并执行版本数量限制；checkpoint 只在一个同步批次完整完成后生成，且每个 scope 只保留最新一个。manifest builder 负责：列举受管目录、过滤 `git` 和临时文件、执行路径边界校验、计算 hash/size、跳过超过单 blob 上限的文件，并返回稳定排序的条目与 manifest hash。

manual 版本和 checkpoint 都引用同一套不可变 blob；checkpoint 淘汰不会影响仍被 baseline/manual 引用的内容。manual 达到上限时默认返回 `VERSION_LIMIT_REACHED`，客户端选择要删除的 manual 后再重试；自动轮转是显式配置，而不是隐式默认行为。

### 5. 恢复先构建临时目录，再原子切换

恢复服务读取最新 checkpoint 的 manifest，逐条打开 blob 写入工作区同级临时目录，并在全部文件校验完成后使用原子目录切换。失败时只清理临时目录并保留原目录；目录缺失时也不以空目录伪造成功。恢复成功后把工作副本变化写入 outbox，并由同步流水线生成新的 checkpoint。

`POST /recover` 默认只允许目录缺失或为空时执行；强制覆盖需要明确参数并经过恢复权限校验。恢复 API、版本恢复 API 和手动版本生成 API 都不返回物理路径。

### 6. API 按业务模块组织，前端用增量状态和请求取消

新增 workspace versioning controller 覆盖版本、diff 和 restore；recovery controller 覆盖 sync-status、sync-retry 和 recover。所有 JSON 成功响应使用统一 envelope，列表接口返回分页对象，文件级 diff 必须分页。每个受影响业务模块维护一个 `apis/<module>.md` 文档，不按 endpoint 拆文件。

前端资源抽屉扩展同步状态和版本入口；版本时间线将 LIVE 置顶；diff 选择器使用 `AbortController` 取消过期请求；同步轮询仅在页面可见时运行，并按 scope 增量合并。破坏性恢复/删除、版本上限和未保存变化均使用确认弹窗，并用文字、图标与 `aria-live` 传达状态，不只依赖颜色。

### 7. 配置与部署采用独立存储边界

复用 `dinghai.file-storage.*` provider 配置，新增 versions bucket、版本上限、单 blob 上限、对账间隔、worker 重试/超时和 GC 宽限期。开发环境可使用 local provider；部署文档必须要求生产 dinghai local root 使用独立磁盘/NFS 或对象存储，否则不宣称具备磁盘故障恢复能力。

## Risks / Trade-offs

- [文件写入与 outbox 非原子] → 以定时对账补偿，前端明确显示最近 checkpoint 时间和可能丢失范围。
- [远端上传慢导致手动生成版本请求时间较长] → 批量上传幂等化、限制单文件大小，并让前端确认键持续 loading；后续可将超大版本生成改为任务化而不改变 manifest 契约。
- [引用计数和 checkpoint 淘汰并发导致误删] → 只在 manifest 事务中调整引用，scope 串行发布，GC 使用宽限期和再次查询确认。
- [本地 provider 与工作区在同一磁盘无法抗磁盘故障] → 部署文档和启动配置校验明确独立存储前提。
- [路径遍历或跨平台 ID 访问泄露文件] → 所有 manifest path 经 `WorkspacePathBoundary` 校验，控制器先做 platform/workspace 查询，错误只返回安全 404/403。
- [二进制和超大文本无法提供行级 diff] → API 明确 `binary`/`truncated` 和 size 变化，前端不尝试渲染内容。

## Migration Plan

1. 发布数据库 migration，创建版本、manifest、blob 索引和 outbox 表及索引；旧版本服务只读旧表，不受新表影响。
2. 发布 blob store、manifest builder 和同步 worker，先启用 local provider，验证 checkpoint 和 GC 指标。
3. 发布版本、diff、恢复 API 及 API 文档，再发布前端入口；旧 `WorkspaceSnapshot` API 保持兼容。
4. 生产切换前确认 dinghai versions bucket 位于独立磁盘/NFS/对象存储，并演练删除工作区、同步失败和磁盘恢复。
5. 回滚时停止新 worker 和新入口；已写入的版本表/blob 保留，旧工作区读写继续可用。重新发布时 worker 可按 outbox 状态幂等续跑。

## Open Questions

无。会影响规范或任务拆分的设计选择已在本文件固定；图片 diff、项目级上限和 WorkspaceSnapshot blob 迁移属于后置能力。
