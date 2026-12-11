# 工作区版本与恢复部署运维手册

本文对应工作区 `references/`、`artifacts/` 的版本、异步同步、checkpoint、blob GC 和灾备恢复能力。

## 1. 生产部署前提

工作区工作副本和版本 blob 必须使用不同的故障域：

- `NEXUM_ROOT_DIRECTORY` 指向工作区工作副本所在磁盘；
- `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` 仅在 provider 为 `local` 时使用，并必须指向独立磁盘或独立挂载（NFS 等）；
- 生产也可以将 `NEXUM_WORKSPACE_VERSION_STORAGE_PROVIDER` 配置为 Dinghai 支持的对象存储 provider；
- 不得把两个 root 配置到同一物理磁盘的同一故障域，否则工作区磁盘损坏时不能提供灾备恢复；
- 版本存储必须使用独立 bucket，默认名称为 `workspace-versions`，不得与 Skill bucket 共用；
- 生产必须注入独立的 `DINGHAI_WORKSPACE_VERSION_SIGNING_KEY` 和 `DINGHAI_WORKSPACE_VERSION_STABLE_ID_KEY`，不要复用开发/测试默认值。

本地开发和 POC profile 默认使用仓库根目录下的 `runtime/` 作为运行时根目录：Maven 启动时默认值为 `NEXUM_RUNTIME_ROOT=../runtime`。Skill 文件、工作区版本 blob、工作区文件、SQLite 数据库和日志都从该目录派生；可使用对应的专用环境变量覆盖单个存储路径。从 Git worktree 启动时，应将 `NEXUM_RUNTIME_ROOT` 显式设置为主项目的绝对 `runtime/` 路径。已有旧版本数据时，先把 `backend/runtime/` 内容复制到 `runtime/`，再启动新配置。`runtime/` 和迁移后的 `backend/runtime/` 遗留目录均已加入 Git 忽略，不应提交到仓库。生产 profile 不使用这个本地默认值，仍要求显式配置生产存储路径。

生产 profile 会在应用启动时执行 Flyway migration。部署前确认数据库账号有 migration 权限，并确认 V24、V25 已成功应用。应用就绪探针：

```bash
curl --fail-with-body http://127.0.0.1:8081/actuator/health/readiness
```

`MANAGEMENT_SERVER_ADDRESS`、`MANAGEMENT_SERVER_PORT` 改变时，按实际管理地址替换上面的命令；管理端口只应通过受控运维网络访问。

## 2. 配置键与环境变量

所有版本配置位于 `nexum.workspace.version`。环境变量名与当前 Spring 配置保持一一对应：

| Spring 键 | 环境变量 | 默认值 | 作用 |
|---|---|---:|---|
| `gc-grace-period` | `NEXUM_WORKSPACE_VERSION_GC_GRACE_PERIOD` | `7d` | 零引用 blob 的最短保留时间 |
| `gc-batch-size` | `NEXUM_WORKSPACE_VERSION_GC_BATCH_SIZE` | `100` | 每轮 GC 最大删除数 |
| `gc-initial-delay` | `NEXUM_WORKSPACE_VERSION_GC_INITIAL_DELAY` | `1h` | 应用启动后首次 GC 延迟 |
| `gc-interval` | `NEXUM_WORKSPACE_VERSION_GC_INTERVAL` | `1h` | GC 两次执行的固定延迟 |
| `max-blob-size` | `NEXUM_WORKSPACE_VERSION_MAX_BLOB_SIZE` | `209715200` | 单文件最大字节数，默认 200 MiB |
| `max-manifest-files` | `NEXUM_WORKSPACE_VERSION_MAX_MANIFEST_FILES` | `20000` | 单个 manifest 最大文件数 |
| `max-count` | `NEXUM_WORKSPACE_VERSION_MAX_COUNT` | `5` | baseline + manual 版本总上限 |
| `on-limit` | `NEXUM_WORKSPACE_VERSION_ON_LIMIT` | `manual` | `manual` 返回上限错误，或 `auto-rotate` 淘汰最旧 manual |
| `sync-claim-timeout` | `NEXUM_WORKSPACE_VERSION_SYNC_CLAIM_TIMEOUT` | `5m` | 异常中断同步 claim 的接管时间 |
| `sync-initial-delay` | `NEXUM_WORKSPACE_VERSION_SYNC_INITIAL_DELAY` | `60s` | 应用启动后首次同步对账延迟 |
| `sync-interval` | `NEXUM_WORKSPACE_VERSION_SYNC_INTERVAL` | `60s` | 定时对账固定延迟；也是最坏 RPO 的主要上界 |
| `startup-recovery-check-enabled` | `NEXUM_WORKSPACE_VERSION_STARTUP_RECOVERY_CHECK_ENABLED` | `true` | 是否在应用就绪后标记待恢复工作区 |

版本 blob 的独立 Dinghai 通道位于 `dinghai.file-storage.buckets.versions`：

| 配置项 | 生产环境变量 |
|---|---|
| `provider` | `NEXUM_WORKSPACE_VERSION_STORAGE_PROVIDER` |
| `bucket` | `NEXUM_WORKSPACE_VERSION_STORAGE_BUCKET` |
| `storage-alias` | `NEXUM_WORKSPACE_VERSION_STORAGE_ALIAS` |
| `local.root` | `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` |
| `security.signing-key` | `DINGHAI_WORKSPACE_VERSION_SIGNING_KEY` |
| `security.stable-id-key` | `DINGHAI_WORKSPACE_VERSION_STABLE_ID_KEY` |

同步 scheduler 在每轮对账后消费 outbox；GC scheduler 按 `gc-initial-delay` / `gc-interval` 调用 blob GC。GC 只删除数据库引用计数为 0 且超过 `gc-grace-period` 的对象，禁止通过文件系统或对象存储控制台手工删除 blob。

## 3. 启动检查与恢复流程

应用就绪后的启动检查只检查有 checkpoint 的未归档工作区：工作区根目录缺失、为空或只包含空目录时，系统将其标记为 `RECOVERING`。检查不会在启动线程中下载 blob，避免独立存储短暂不可用阻塞应用启动。

实际恢复通过 API 显式触发：

```bash
curl --fail-with-body -X POST \
  "https://<api-host>/api/v1/workspaces/<workspace-id>/recover" \
  -H "Authorization: Bearer <access-token>"
```

恢复服务会从 `references`、`artifacts` 各自最近的 checkpoint 准备临时目录，校验大小和 SHA-256 后原子切换。返回 `status=recovered` 后再检查同步状态：

```bash
curl --fail-with-body \
  "https://<api-host>/api/v1/workspaces/<workspace-id>/sync-status" \
  -H "Authorization: Bearer <access-token>"
```

工作区已有普通文件时恢复接口返回 `status=not_required`，不会覆盖工作副本。blob 不可读、摘要不匹配或切换失败时返回 `503 WORKSPACE_RECOVERY_FAILED`，工作区保持 `RECOVERING`，确认存储恢复后重复调用即可重试。

## 4. RPO 运行口径

版本存储是异步持久化。磁盘故障时，最多丢失最近 checkpoint 之后尚未完成同步的变更：

- 上传、文件保存和任务完成会立即写入 outbox，正常情况下 RPO 通常为秒级；
- 定时对账以 `sync-interval` 为周期兜底，保守估算 `RPO <= sync-interval + 本批上传耗时`；
- `sync-status.lastSyncedAt` 是用户可见的最近成功同步时间，`pendingCount` 和 `failedCount` 反映当前恢复点风险；
- 独立存储不可用时，先恢复存储连通性，再对失败 scope 调用 `POST /sync-retry`，不要直接删除 outbox 或 checkpoint。

建议生产告警：

1. `failedCount > 0` 持续超过一个同步周期；
2. `pendingCount > 0` 持续超过 `sync-claim-timeout` 的两倍；
3. `lastSyncedAt` 距当前时间超过业务允许的 RPO；
4. 工作区状态为 `RECOVERING`。

## 5. 故障处理清单

1. 暂停对受影响工作区的写入，记录工作区 ID、scope 和最近同步时间。
2. 检查工作区磁盘、版本存储 provider、bucket/root、数据库连接和应用 readiness。
3. 先恢复独立存储可读性，再调用 `/recover`；不要手工创建空目录冒充恢复成功。
4. 确认返回 `recovered`、工作区状态回到 `READY`，并核对 `sync-status`。
5. 对仍为 `failed` 的 scope 调用 `/sync-retry`，观察下一轮 checkpoint 是否生成。
6. 保留故障时间窗口和 RPO 证据；不要手动清理 `workspace-versions` 中的对象。

## 6. 配置与敏感信息检查

提交前和发布前执行：

```bash
git ls-files | rg -i '(^|/)(secrets?|artifacts?)/|(^|/)\.env([.]|$)|credentials|private[-_]?key' \
  | rg -v '(^|/)\.env\.example$'
find . -type f \( -path '*/secrets/*' -o -path '*/artifacts/*' \) -not -path './.git/*' -print
```

第一条应无输出（仓库中的 `.env.example` 模板已排除）；第二条只允许输出明确属于本地运行时或测试夹具的文件，生产密钥只能通过部署平台 secret 注入，不能写入仓库、migration、日志或 API 响应。
