# Design

## Context

See `proposal.md` for the motivation. 当前 Spring Boot 配置在 dev、poc 和公共 logging 配置中散落使用 `./runtime/...`，而进程通常从 `backend` 或任务 worktree 启动，导致本地文件存储与 worktree 生命周期绑定。

## Goals / Non-Goals

**Goals:**

- 用 `NEXUM_RUNTIME_ROOT` 为本地运行时目录提供统一入口。
- 让 dev、poc 的 SQLite、Skill、工作区版本包、工作区和日志默认落到项目根目录 `runtime/`。
- 让独立存储变量继续拥有更高优先级。
- 让 `.gitignore` 覆盖整个项目根目录 `runtime/`。
- 保持 test 的临时目录和 prod 的显式持久化配置不变。

**Non-Goals:**

- 不迁移生产对象存储，不新增外部存储依赖。
- 不修改数据库中的 `objectKey`、Skill 版本或工作区版本数据。
- 不自动恢复已经被删除的 ZIP 文件。

## Decisions

### 使用统一根目录变量拼接本地路径

dev、poc 和公共 logging 配置使用 `${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}` 作为 Maven 启动时的默认根目录，再拼接各自子目录。这样 Spring Boot 以 `backend/` 为项目基准目录时得到仓库根 `runtime/`；从 Git worktree 或其他目录启动时必须显式设置绝对路径。各专用变量，例如 `NEXUM_SKILL_STORAGE_ROOT` 和 `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT`，继续包裹在更高优先级的占位符中。

### 只在本地 profile 提供默认值

生产 profile 保持 `NEXUM_SKILL_STORAGE_ROOT` 和 `NEXUM_WORKSPACE_VERSION_STORAGE_ROOT` 必填，不复用本地默认值。测试 profile 继续用 `java.io.tmpdir`，避免测试污染开发文件。

### 根目录整体忽略

在项目根 `.gitignore` 的托管块中加入 `runtime/`。相比逐个忽略子目录，整体忽略能覆盖未来新增的本地数据库、缓存、日志和临时文件，降低误提交风险。

### 文档约束启动目录

README 的本地 POC 命令从仓库根目录通过 `mvn -f backend/pom.xml spring-boot:run` 启动，并使用 `${user.dir}/../runtime` 路径。需要从 worktree 启动时，文档明确要求设置共享的 `NEXUM_RUNTIME_ROOT`。

## Risks / Trade-offs

- [相对路径仍取决于进程工作目录] → 文档统一从仓库根目录启动，并允许通过 `NEXUM_RUNTIME_ROOT` 指定绝对路径。
- [旧 `backend/runtime` 数据不会自动移动] → 提供一次性迁移命令和保持 `objectKey` 不变的迁移说明，迁移后无需改数据库。
- [误把本地数据带入发布包] → `.gitignore`、`git check-ignore` 和提交前卫生检查共同验证。

## Migration Plan

1. 更新配置、`.gitignore`、环境变量模板和启动文档。
2. 停止本地后端，将 `backend/runtime` 内容复制到项目根目录 `runtime`，保留相对对象 Key。
3. 从项目根目录启动 dev 或 poc profile，验证已存在对象可读、新上传对象写入根目录 `runtime`。
4. 确认服务稳定后，旧 `backend/runtime` 仅作为可选清理项，不在代码提交中保存任何运行文件。
5. 回滚时恢复旧配置变量即可；数据库和对象 Key 不变。
