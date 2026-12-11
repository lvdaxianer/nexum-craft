# 本地运行时目录迁移设计

## 背景

当前开发和 POC 配置使用相对进程工作目录的 `./runtime/...`。后端从某个 Git worktree 启动时，Skill ZIP 和工作区版本包会被写入该 worktree；清理 worktree 会删除文件，但 PostgreSQL 中的资源元数据和对象 Key 仍然存在，后续发布或场景模板校验会报“资源无效”。

## 目标

- 本地运行数据默认位于项目根目录的 `runtime/`，不位于 `backend/` 或任务 worktree 内。
- `runtime/` 及其所有子目录不进入 Git。
- 开发和 POC 的 Skill、工作区版本包、工作区目录、SQLite 数据库和日志使用统一根目录。
- 保留独立环境变量覆盖，允许 CI、测试和生产使用独立存储。
- 不改变生产 profile 的显式持久化配置和对外 API。

## 方案

引入 `NEXUM_RUNTIME_ROOT`，Maven 启动时默认值为 `${user.dir}/../runtime`，并在各本地配置中通过它拼接本地路径：

| 数据 | 默认路径 |
|---|---|
| Skill 文件 | `${user.dir}/../runtime/skill-files` |
| 工作区版本包 | `${user.dir}/../runtime/workspace-version-blobs` |
| 工作区目录 | `${user.dir}/../runtime/workspaces` |
| POC SQLite | `${user.dir}/../runtime/nexum-craft.sqlite` |
| 应用数据 | `${user.dir}/../runtime/data` |
| 日志 | `${user.dir}/../runtime/logs` |

独立变量优先级高于统一根目录，例如 `NEXUM_SKILL_STORAGE_ROOT` 明确设置后，不再使用 `NEXUM_RUNTIME_ROOT/skill-files`。测试 profile 继续使用系统临时目录，生产 profile 继续要求显式配置存储路径。

本地启动文档从项目根目录执行 Maven 命令；由于 Maven 项目基准目录是 `backend/`，默认 `${user.dir}/../runtime` 稳定解析到项目根目录。如果从 worktree 或其他目录启动，必须使用 `NEXUM_RUNTIME_ROOT` 指向主项目的共享 `runtime` 目录。

## 迁移与恢复

代码配置变更不会自动移动已有文件。开发者首次升级时将原 `backend/runtime` 内容复制到项目根目录 `runtime`，确认服务使用新路径后再清理旧目录。数据库中的 `objectKey` 保持不变，因此只要对象按相同相对 Key 被迁移，现有 Skill 和版本无需改库。

此前已经丢失的对象文件无法从数据库恢复，只能重新上传原始 ZIP；本次修复保证后续 worktree 清理不会再次删除主项目运行数据。

## 验证

- 配置测试确认 dev、POC、日志和模板路径都引用 `NEXUM_RUNTIME_ROOT`，且独立变量仍可覆盖。
- `git check-ignore` 确认 `runtime/`、Skill ZIP、SQLite 和日志均被忽略。
- 运行后端测试和构建。
- 从项目根目录启动服务，上传 Skill 后确认 ZIP 落在根目录 `runtime/skill-files`，不落在任何 `.claude/worktrees` 下。
