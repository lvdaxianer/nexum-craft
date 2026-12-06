# 09 工作区版本管理与可恢复存储

> 平台级版本能力：**不依赖项目是否为 Git 仓库**，`references/`、`artifacts/` 和 Git 类型工作区的 `git/` 受管目录的任何修改都可对比、可回退；工作区内容异步持久化到独立存储（dinghai file-storage），本地磁盘故障后可从最近同步点恢复。
>
> 状态：设计定稿（2026-12-06）· 本文档是开发交接稿，可直接作为 OpenSpec change 的输入。
>
> 交互原型：`assets/workspace-versioning/mockup.html`（浏览器直接打开），截图 `shot-1/2/3.png`。

## 1. 背景与目标

工作区资源面板中有三类目录：

| 目录 | 内容 | 版本体系 |
|---|---|---|
| `references/` | 需求与资料（用户上传） | 纳入平台版本体系 |
| `artifacts/` | 阶段产物（Agent 生成 / 用户上传） | 纳入平台版本体系 |
| `git/` | Git 项目代码工作树 | Git 类型工作区纳入平台版本体系；`.git`、构建产物、依赖和 `.gitignore` 命中路径排除 |
| `other/` | 临时、辅助或无法归类的文件 | 可写，但不监控、不 diff、不进入版本、同步和恢复 |
| `git/` | 代码工作树 | **不纳入**，由 Git 自己管理 |

目标：

1. 无论项目是否为 Git 仓库，受管目录的文件被修改后都能 **diff**（任意两个版本之间、版本与当前工作副本之间）。
2. 用户可手动 **生成版本**（v2、v3…），v1 为创建时自动生成的 **基线版本**，永久保留。
3. 版本数量上限 **可配置**（默认 5），到达上限不硬报错，走淘汰策略。
4. 工作区内容 **异步持久化到 dinghai 存储**，本地磁盘丢失后可恢复到最近同步点（RPO 可视化）。

非目标：

- 不做 Git 工作树的版本（`git/` 目录跳过）。
- 不做多人实时协同编辑冲突合并（本期只有单写者 + 乐观并发）。
- 不强制二进制文件的内容级 diff（只标注"已变更"）。

## 2. 核心概念

| 概念 | 说明 |
|---|---|
| **工作副本（Live）** | 磁盘上的工作区目录，Agent 与用户直接读写，永远是"最新状态" |
| **版本（Version）** | 手动生成的里程碑快照：v1（基线）、v2、v3…，带说明、创建人、时间 |
| **基线（Baseline）** | v1，目录首次纳入版本体系时自动创建，**不可删除、不可淘汰** |
| **Checkpoint（自动检查点）** | 文件变更后的自动备份（不进 v 序列），是异步同步的产物，用于磁盘恢复，UI 不暴露为版本 |
| **Manifest** | 一个版本/检查点的完整文件清单：虚拟路径 → blob hash + size |
| **Blob** | 文件内容块，按内容 hash 寻址，**扁平存储、落盘只读、跨版本去重** |

关键设计：**逻辑上每个版本都是全量清单，物理上内容只存一份**。两个版本的 manifest 一对比即得 diff（路径同 hash 不同 = 修改；单侧存在 = 新增/删除；hash 相同直接跳过）。这与 Git 底层（objects + tree）同构，但 manifest 是不可变整体提交，无增量链脆弱性问题。

## 3. 存储设计

### 3.1 存储通道：复用 dinghai file-storage

- 现有 `SkillFileStorage` 端口 + `DinghaiSkillFileStorage` 实现（`backend/src/main/java/com/nexumcraft/platform/skill/service/`）已验证"端口 + provider 可切换（local / 对象存储）"模式。
- 本期新增 **`WorkspaceBlobStore`** 端口（store / open / delete / exists），默认实现走 dinghai file-storage，**独立 bucket**：`workspace-versions`。
- 配置沿用 `dinghai.file-storage.*` 结构，新增 `dinghai.file-storage.buckets.versions` 等键；开发环境 provider=local 即可。

> ⚠️ **部署前提（必须写进部署文档）**：若 dinghai 的 local 根目录与工作区在同一物理磁盘，"磁盘丢失可恢复"不成立。生产部署 dinghai 必须指向独立磁盘 / NFS / 对象存储 provider。

### 3.2 三层数据

```
dinghai（blob 内容，扁平）
  workspace-versions/{platformId}/{hash[0:2]}/{hash[2:4]}/{hash}
    ← 文件内容按 hash 寻址，落盘后永不修改；同内容跨版本、跨路径只存一份

PostgreSQL（元数据）
  workspace_version     版本记录
  version_file          manifest 条目
  blob_object           blob 索引 + 引用计数
  workspace_sync_entry  待同步 outbox 队列
```

### 3.3 表结构（DDL 草案）

```sql
-- 版本记录（含 checkpoint：kind 区分）
CREATE TABLE workspace_version (
  id            UUID PRIMARY KEY,
  platform_id   VARCHAR(64)  NOT NULL,
  workspace_id  UUID         NOT NULL,
    scope_dir     VARCHAR(64)  NOT NULL,          -- 'references' | 'artifacts' | 'git'（按受管目录分别版本化）
  kind          VARCHAR(16)  NOT NULL,          -- 'baseline' | 'manual' | 'checkpoint'
  version_no    INT,                            -- 仅 baseline/manual 有值：1,2,3…；checkpoint 为 NULL
  label         VARCHAR(128),                   -- 用户填写的版本说明
  manifest_hash VARCHAR(64)  NOT NULL,          -- manifest 内容 hash（幂等键之一）
  file_count    INT          NOT NULL,
  total_bytes   BIGINT       NOT NULL,
  created_by    VARCHAR(64)  NOT NULL,          -- 用户 ID 或 'system'
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  UNIQUE (workspace_id, scope_dir, version_no)  -- version_no 非空时唯一（PG 需用部分唯一索引）
);

-- manifest 条目
CREATE TABLE version_file (
  version_id    UUID         NOT NULL REFERENCES workspace_version(id),
  path          TEXT         NOT NULL,          -- 相对 scope_dir 的虚拟路径
  blob_hash     VARCHAR(64)  NOT NULL,
  size_bytes    BIGINT       NOT NULL,
  PRIMARY KEY (version_id, path)
);

-- blob 索引（引用计数用于 GC）
CREATE TABLE blob_object (
  platform_id   VARCHAR(64)  NOT NULL,
  hash          VARCHAR(64)  NOT NULL,
  size_bytes    BIGINT       NOT NULL,
  ref_count     INT          NOT NULL DEFAULT 0,
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  PRIMARY KEY (platform_id, hash)
);

-- 同步 outbox
CREATE TABLE workspace_sync_entry (
  id            BIGSERIAL PRIMARY KEY,
  workspace_id  UUID         NOT NULL,
  scope_dir     VARCHAR(64)  NOT NULL,
  op            VARCHAR(8)   NOT NULL,          -- 'upsert' | 'delete'
  path          TEXT         NOT NULL,
  blob_hash     VARCHAR(64),                    -- upsert 时必填
  status        VARCHAR(16)  NOT NULL,          -- 'pending' | 'uploading' | 'done' | 'failed'
  retry_count   INT          NOT NULL DEFAULT 0,
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
```

## 4. 异步同步机制（可恢复性的核心）

工作副本直写本地磁盘（现状不变，保证体验），**outbox 队列 + 后台 worker** 把内容异步搬到 dinghai。

### 4.1 同步流水线

```
文件变更（上传 / 保存 / Agent 任务完成 / 定时对账发现）
  → 写 workspace_sync_entry（pending）
  → worker 领取（status=uploading）：
      1. 计算内容 hash
      2. blob 不存在则上传 dinghai（临时文件 + 原子 rename / 服务端幂等 put）
      3. blob_object 插入或 ref_count+1
      4. entry 置 done
  → 一批 entry 全部 done 后，生成 checkpoint：
      汇总当前 scope_dir 文件清单 → 写 workspace_version(kind=checkpoint) + version_file
      【manifest 最后提交】——恢复点永远指向完整的 blob 集合
```

### 4.2 规则

1. **manifest 最后提交**：先传完所有 blob，再提交 checkpoint manifest。中途宕机只留孤儿 blob（GC 可回收），绝不留下指向缺失内容的恢复点。
2. **全程幂等**：blob 按 hash 存，重复上传无害；worker 崩溃重启后按 entry 状态续跑；`manifest_hash` 与上一 checkpoint 相同则跳过（无变化不产生新 checkpoint）。
3. **触发时机**：上传完成、文件保存、Agent 任务完成 → 立即入队；另有 **定时对账（默认 60s，可配置）** 扫描受管目录与最新 checkpoint 的 manifest 差异，漏记的补入队。
4. **删除传播**：文件删除记 `op=delete`，只在下一个 manifest 中移除路径；blob 不立即删，由引用计数归零后 GC。
5. **checkpoint 保留策略**：每个 scope_dir 仅保留**最近 1 个 checkpoint**（新 checkpoint 提交后，旧 checkpoint 的 manifest 引用释放，进入 GC 流程）。checkpoint 是恢复点，不是历史。
6. **同步状态查询**：前端轮询 `GET .../sync-status`，返回每个 scope_dir 的 `pending 数 / 最后同步时间 / 失败数`。

### 4.3 恢复流程（磁盘丢失 / 新实例）

```
1. 检测：工作区目录缺失或为空，但 DB 存在该工作区的 checkpoint
2. 取该 scope_dir 最新 checkpoint 的 manifest
3. 逐条从 dinghai 拉取 blob → 写入临时目录 → 全部就绪后原子切换为工作区目录
4. 工作区状态恢复为 READY，界面提示"已从 HH:mm 的同步点恢复"
5. 任一 blob 拉取失败 → 整体失败，进入可重试的 RECOVERING 状态，不做半恢复
```

### 4.4 RPO（可能丢失多少）

异步意味着磁盘丢失时，**最近一次 checkpoint 之后的改动会丢**。控制手段：

- 高频事件立即入队（上传/保存/任务完成），正常场景 RPO ≈ 秒级；
- 定时对账兜底，最坏 RPO = 对账间隔 + 上传耗时；
- UI 常驻显示"已同步 HH:mm"，让用户对可恢复程度有预期（见 §7 画面 1）。

## 5. 版本规则

1. **v1 基线**：scope_dir 首次纳入版本体系时自动创建（`kind=baseline`，`created_by=system`），不可删除、不参与淘汰。
2. **手动生成版本**：用户点击"生成版本"（可填说明）→ 后端对当前工作副本生成 manifest → `kind=manual`，`version_no = max+1`。
3. **上限可配置**：`nexum.workspace.version.max-count`（默认 5，平台级配置，可演进为项目级覆盖）。上限只约束 `baseline+manual` 的数量，checkpoint 不计。
4. **到达上限**：生成版本接口返回业务错误 `VERSION_LIMIT_REACHED`（携带现有版本列表），前端弹"淘汰旧版本"对话框；或按配置 `on-limit=auto-rotate` 自动淘汰最旧的非基线 manual 版本。**默认 manual 模式**（用户显式选择淘汰谁）。
5. **删除版本**：仅允许删除 `kind=manual` 且非当前最新 manual 的版本？——否，允许删除任意 manual 版本（含最新），删除 = 释放其 manifest 引用，GC 回收独占 blob。删除是红色破坏性操作，需确认弹窗。
6. **恢复版本**：将某版本的 manifest 内容写回工作副本。**高危操作**：
   - 恢复前若工作副本相对最近版本有未生成版本的变化，确认弹窗必须明示"N 处未保存变化将被覆盖"，并提供 **"先为当前状态生成版本"勾选项（默认勾选）**；
   - 恢复本身实现为：新 manifest 落盘 → 触发一次同步入队 → 生成 checkpoint。

## 6. Diff 行为

| 层级 | 行为 |
|---|---|
| **文件级**（必做） | 两个 manifest 对比 → 变更清单：新增 / 修改 / 删除 + 每文件 size 变化。文本文件附带行数统计（+n −m） |
| **文本行级**（必做） | 拉取两个 blob 内容做行级 diff，前端用已有依赖 `dinghai-diff-viewer` 渲染（红删绿增、左右分栏） |
| **二进制** | 不渲染内容 diff，显示"已变更 · 1.2 MB → 1.4 MB"；图片类可后续加并排预览（后置） |
| **文本判定** | 按扩展名白名单（md/txt/json/yaml/java/ts/…）+ 内容嗅探（前 8KB 无 NUL 字节）双保险；超大文件（>2MB）不做行级 diff，只给文件级结论 |

对比端点支持 **任意两个版本**，以及 **版本 ↔ 当前工作副本**（工作副本侧实时计算临时 manifest，与目标版本对比）。

## 7. 前端交互设计

原型源文件：[`assets/workspace-versioning/mockup.html`](assets/workspace-versioning/mockup.html)

### 画面 1 · 资源面板（同步状态 + 版本入口）

![资源面板](assets/workspace-versioning/shot-1.png)

- 每个受管目录一张卡片：右上 **同步状态徽标**（三态），右下 **版本入口** `v3 · 3/5 版本 ▸`。
- 同步三态：`✓ 已同步 HH:mm`（绿）/ `⟳ 同步中…`（蓝）/ `⚠ 同步失败 · 重试`（红，点击触发重试）。失败态**常驻**，直到重试成功，不允许只用 toast 一闪而过。
- `git/` 卡片标注"由 Git 管理，不参与版本快照"，无版本入口。
- 面板顶部一句话心智：**"随时自动备份，手动生成版本，任何版本可对比、可回退。"**
- 面板底部一行："内容已持久化到独立存储，磁盘故障可从最近同步点恢复。"

### 画面 2 · 版本时间线

![版本时间线](assets/workspace-versioning/shot-2.png)

- **当前工作副本**永远置顶（绿色 LIVE 卡片）：显示最近编辑时间 + 同步状态；相对最近版本有变化时挂琥珀色提示条"相对 vN 有 X 个文件变化 → 查看差异 / 对比基线 v1 ▾"；主按钮"＋ 生成版本"在此卡片内。无变化时显示"与 vN 一致"。
- 向下依次 v3、v2…，每卡：标题（vN + 说明）、时间 / 创建人 / 文件数、操作"与当前对比 / 恢复此版本"。
- **v1 基线**用菱形节点 + 橙色"基线"标签，标注"不可删除"，无删除入口。
- 右上"版本 N/上限"。达到上限时"生成版本"可点击，弹淘汰对话框（列出可淘汰的 manual 版本，选择后先删再生成）。

### 画面 3 · 差异对比

![差异对比](assets/workspace-versioning/shot-3.png)

- 顶部两个下拉选择对比双方：任意版本 ↔ 任意版本、版本 ↔ 当前工作副本。
- 上半 **文件级清单**：修改（琥珀）/ 新增（绿）/ 删除（红）徽标 + 路径 + `+n −m`；二进制行显示"已变更 · 大小变化"。
- 点击文件进入下半 **行级 diff**（左右分栏，红删绿增），实现使用项目已有依赖 `dinghai-diff-viewer`，不引入新 diff 组件。

### 交互规矩（必须遵守，来自项目交互规范）

1. **生成版本**：弹窗填说明（可空）→ 确认键 loading 直到终态，弹窗期间防重复提交 → 成功后时间线插入新版本、当前卡"变化数"清零；失败保留输入可重试。
2. **恢复版本 / 删除版本**：红色破坏性视觉 + 确认弹窗；恢复弹窗必须包含"先为当前状态生成版本"勾选（默认勾选）与覆盖警告。
3. **同步状态轮询**：页面可见时 10s 轮询 `sync-status`，`visibilitychange` 隐藏时暂停；状态更新按 scope_dir 增量合并，不整面板重渲染。
4. **diff 请求竞态**：快速切换对比目标时用 `AbortController` 取消过期请求，旧响应不得覆盖新状态。
5. **空状态**：仅有 v1 时，时间线显示引导文案"生成版本后可随时对比和回退"。
6. **长列表**：版本列表和文件变更清单均分页/虚拟滚动（版本数受上限约束通常很小，文件清单可能很大——文件级清单接口必须分页）。
7. **可访问性**：同步状态、变化数等不只靠颜色传达，配文字/图标；状态变化用 `aria-live` 区域播报。

## 8. API 草案

统一前缀 `/api/v1/workspaces/{workspaceId}`，遵循 `apis/response-contract.md` 响应契约与平台鉴权边界（platform-scoped，参考 `workspace-resource-management` spec）。

```
# 版本
POST   /versions                          生成版本  body: { scopeDir, label? }
                                          错误: 409 VERSION_LIMIT_REACHED（body 携带现有版本列表）
GET    /versions?scopeDir=references&page=&size=     版本列表（倒序，含 file_count/label/created_by）
GET    /versions/{versionId}              版本详情 + manifest 分页
DELETE /versions/{versionId}              删除版本（仅 manual；基线返回 400 BASELINE_IMMUTABLE）
POST   /versions/{versionId}/restore      恢复版本  body: { snapshotCurrent: true }
                                          → snapshotCurrent=true 时先为当前生成 manual 版本再恢复

# 对比
GET    /diff?scopeDir=&from=v3|current&to=current|v2&page=&size=
       → 文件级变更清单 [{path, changeType, addLines, delLines, sizeFrom, sizeTo, binary}]
GET    /diff/file?scopeDir=&from=&to=&path=
       → 单文件内容 { fromContent, toContent, truncated, binary }（前端交给 dinghai-diff-viewer）

# 同步
GET    /sync-status                       → [{ scopeDir, state: synced|syncing|failed, pendingCount, lastSyncedAt, failedCount }]
POST   /sync-retry                        手动重试失败 entry  body: { scopeDir }

# 恢复（运维/自动）
POST   /recover                           从最近 checkpoint 重建工作区（幂等；工作区非空且非强制时 409）
```

## 9. 与现有代码的衔接点

| 现有资产 | 复用方式 |
|---|---|
| `PlatformRootService` / `WorkspacePathBoundary` | 工作副本路径解析与越界保护，版本/恢复写盘必须走同一边界 |
| `WorkspaceTerminalService`（上传，`.upload-*.tmp` 临时文件模式） | 上传完成后追加"写 outbox entry"钩子 |
| `CodingWorkspaceService`（文件保存） | 同上，保存后入队 |
| `SkillFileStorage` + `DinghaiSkillFileStorage`（dinghai 通道） | 新端口 `WorkspaceBlobStore` 参照同一模式实现，bucket=`workspace-versions` |
| `WorkspaceSnapshot`（现有快照，整目录复制） | **本期不动**；后续演进方向是快照底层迁到 blob 存储（去重省空间），在 tasks 里列为后置项 |
| 前端 `dinghai-diff-viewer` 依赖 | 行级 diff 渲染，禁止新引 diff 库 |
| 前端"工作区资源"抽屉组件 | 画面 1 在其上扩展；时间线/对比作为抽屉内二级页 |

## 10. 边界与异常场景

| 场景 | 行为 |
|---|---|
| 生成版本时工作副本与最近版本完全一致 | 返回 `409 NO_CHANGES`，前端提示"没有新变化" |
| 恢复版本中途失败 | 工作副本处于临时目录构建阶段，原目录未动；切换是原子的，失败即清理临时目录并报错 |
| 磁盘丢失后恢复时 dinghai 不可用 | 工作区进入 `RECOVERING(failed)`，可重试；不创建空目录冒充恢复成功 |
| checkpoint 与手动版本并发 | manifest 生成按 scope_dir 加锁（DB 行锁/advisory lock），串行化 |
| 大文件 | 单 blob 上限可配置（默认 200MB），超限文件不参与版本化并在 UI 标注"未纳入版本" |
| 删除工作区 | 级联删除 version/manifest/outbox 记录，释放 blob 引用；blob 由 GC 异步回收（宽限期 7 天，可配置） |
| 同名文件改名/移动 | manifest 层识别为 delete+add（MVP 不做 rename 检测，diff 清单显示一删一增即可） |
| 版本上限被管理员调小 | 不自动删除现有版本；超出部分禁止新增，UI 提示先淘汰 |

## 11. 实施拆分建议（供 OpenSpec tasks 参考）

1. **存储层**：`WorkspaceBlobStore` 端口 + dinghai 实现 + 4 张表 Flyway migration + GC 任务。
2. **同步层**：outbox 写入钩子（上传/保存/任务完成）、worker、定时对账、checkpoint 生成、sync-status 接口。
3. **版本层**：生成/列表/删除/恢复版本接口 + 上限与淘汰策略 + 基线自动创建。
4. **对比层**：manifest diff + 文件内容 diff 接口。
5. **前端**：资源面板改造（画面 1）→ 版本时间线（画面 2）→ 差异对比（画面 3）→ 恢复流程与弹窗。
6. **恢复层**：`POST /recover` + 启动时工作区缺失检测 + RECOVERING 状态。
7. **后置**：现有 WorkspaceSnapshot 迁移到 blob 存储；图片并排 diff；项目级上限覆盖。

每一步的验收都必须包含：正常路径 + §10 中对应异常路径 + 权限边界（跨平台 404）。

## 12. 验收标准（摘要）

- 非 Git 项目上传 `references/需求.md`，修改后"对比基线 v1"能展示行级 diff。
- 生成 v2…v5 后第 6 次生成返回上限提示，可选择淘汰 v2 后成功生成。
- 删除本地工作区目录后调用恢复，工作区回到"已同步 HH:mm"时点的内容，未同步的改动按提示丢失。
- 停掉 dinghai 后修改文件，资源面板出现"同步失败 · 重试"且常驻；恢复 dinghai 重试后回到"已同步"。
- 全程跨平台访问返回安全 404，物理路径不出现在任何 API 响应中。
