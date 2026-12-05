# 02 领域模型与接口

## 1. 实体关系

```
PlatformInstance 1──n Project 1──n Workspace 1──n DeliveryRound 1──1 ChatSession
                       │             │                    （问答项目：Workspace 1──1 主 Session）
                       │             ├── n ReferenceMaterial（用户上传 → references/）
                       │             └── n ArtifactVersion（经 Round 归属到阶段）
                       └── 绑定：textModelId / multimodalModelId（+ 配置快照）
```

关键约束：

- `Workspace` 必有 `references/`；`git/` 可选，来源类型创建后不可变更。
- `DeliveryRound` 仅代码交付模板可创建；**同一工作区同时最多 1 个 ACTIVE Round**。
- `ChatSession` 由业务绑定表持有 `runtimeSessionId`，`(workspace_id, round_id) → session` 唯一约束。
- 阶段顺序由模板状态机强制：只能前进一格，或驳回后原地升版本。

![领域模型三方关系](assets/domain-relations.png)

## 2. 数据模型（核心表）

| 表 | 关键字段 | 说明 |
|---|---|---|
| `platform_settings` | `workspace_root, root_status, quota_*` | 根目录校验结果缓存 |
| `project` | `id, name, scenario_template_id, code_source(GIT/DIR/BLANK/null), text_model_id, multimodal_model_id, model_snapshot(json), status(PROVISIONING/READY/FAILED/DELETED), created_by` | `status` 支撑创建状态机；模板化替代硬编码 type |
| `workspace` | `id, project_id, seq(id01…), path, git_status(NONE/READY/FAILED), forked_from, status, lock_version` | `seq` 生成目录名，不用名称 |
| `reference_material` | `id, workspace_id, filename, path, size, sha256, uploaded_by` | 对应 `references/`；软删 |
| `scenario_template` | `id, key, stages(json), executors(json), needs_git, artifact_policies(json)` | 场景即配置 |
| `delivery_round` | `id, workspace_id, round_no, current_stage, status(ACTIVE/DONE/ABORTED), session_id` | 唯一活跃约束 |
| `artifact_version` | `id, round_id, stage, version, path, sha256, review_status(PENDING/APPROVED/REJECTED), review_comment, reviewed_by, supersedes_id, lock_version` | 不可变；驳回生成新行 |
| `test_execution` | `id, round_id, command_template, params, workdir, exit_code, started_at, ended_at, summary, log_path, status` | 命令模板化，日志截断落盘 |
| `deployment` | `id, round_id, artifact_version_id, build_result, deploy_dir, manifest(json), health_status, accepted_by, accepted_at` | 必须绑定产物版本（可溯源） |
| `chat_session_binding` | `session_id(runtime), project_id, workspace_id, round_id(null), kind(DELIVERY/QA_MAIN/ANALYSIS…), status(ACTIVE/ORPHANED/BROKEN/ARCHIVED)` | 对账任务依据 |
| `idempotency_key` | `key, user_id, endpoint, resource_id, created_at` | 幂等兜底 |
| `audit_log` | 扩展动作枚举 | 创建/审核/执行/删除全覆盖；与业务动作同事务 |

## 3. API 边界（`/api/v1`）

```
POST   /projects                        # 幂等（Idempotency-Key）；同步返回或 202 + provisioningId
GET    /projects/:id/provisioning       # 初始化进度（轮询或 SSE）
GET    /projects  /projects/:id
POST   /projects/:id/workspaces         # 幂等；含 Fork 参数 {forkFrom}
POST   /workspaces/:id/materials        # 上传参考资料（multipart，tmp+原子移入）
GET    /workspaces/:id/session          # get-or-create，服务端保证不重复建
POST   /workspaces/:id/rounds           # 新交付轮次（代码交付模板）
POST   /rounds/:id/stages/:stage/generate
GET    /rounds/:id/artifacts?stage=
POST   /artifacts/:id/review            # {decision, comment, version(lockVersion)} 乐观锁
POST   /rounds/:id/tests                # {templateId, params} 仅白名单模板
POST   /rounds/:id/deployments
POST   /deployments/:id/accept
GET    /sessions/:id/events             # SSE，支持 Last-Event-ID 续传 + 心跳
POST   /sessions/:id/messages           # {clientMessageId, content, attachments} 去重
GET    /platform/root-status            # 前端进创建页先查；不合格禁用表单
```

**边界原则**：客户端永远不传路径、不传 shell 命令、不传 runtimeSessionId；一切内部标识由服务端解析。安全三件套：Git URL SSRF 白名单、路径 resolve 后前缀校验、命令仅允许平台预置模板 + 参数。

## 4. 平台目录结构

平台根目录 A 是所有项目与工作区的物理存储边界。为空、无效、不存在、非目录、不可读写或未过安全校验时：**禁止新建项目**——前端禁用提交、后端硬拒绝、给出明确错误，三者缺一不可。

```
A/                                  # 平台根目录（启动时 + 每次创建前校验）
├── _platform/
│   ├── tmp/                        # 上传/克隆临时区，事务完成后原子移入正式位置
│   ├── trash/                      # 软删除回收站，保留 N 天（默认 30）后 GC
│   └── locks/                      # 目录级文件锁（创建 / Fork 防并发）
└── {projectId}/                    # 例如 uu
    └── {workspaceId}/              # 例如 id01；Fork 产生 id02
        ├── references/             # 必选：用户上传的原始资料
        │   ├── raw/  prd/  openspec/  design/  api/  assets/
        ├── artifacts/              # 阶段产物：{roundNo}/{stage}/v{n}/
        └── git/                    # 可选：用户显式选择代码来源才创建
```

要点：

- **references 只放用户上传的原始资料；阶段产物放 artifacts/**，两者不混。
- 目录名一律用 ID / 序号，不用用户输入的名称（天然规避重名与路径注入）。
- Fork：references **物理复制**（独立演进）、git 本地 clone（独立分支起点）、artifacts **不复制**（属历史轮次）；新工作区记录 `forkedFrom`，创建新 Session。
- 备份要求：业务库与 `A/` 必须同一快照点备份，否则恢复后必然出现对账异常。
