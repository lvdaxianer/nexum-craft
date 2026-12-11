# Local Runtime Storage

## Purpose

为本地开发和 POC 运行提供不依赖 Git worktree 生命周期的持久化文件目录，避免运行时文件随任务 worktree 清理而丢失，并保证本地数据不会进入仓库。

## Requirements

### Requirement: Local runtime data uses a stable ignored root

系统 SHALL 将开发和 POC 的本地运行时数据默认写入项目根目录的 `runtime/` 子目录，并确保该目录及其内容不会被 Git 跟踪。

#### Scenario: Development Skill upload survives worktree cleanup

- **WHEN** 管理员在开发环境上传 Skill，随后删除或切换任务 worktree
- **THEN** Skill ZIP 保留在主项目 `runtime/skill-files` 下，资源元数据仍能读取该文件

#### Scenario: Local runtime files are ignored

- **WHEN** 本地生成 Skill ZIP、工作区版本包、SQLite 数据库或日志
- **THEN** Git 将这些文件判定为忽略文件，`git status` 不显示它们

### Requirement: Local runtime roots support explicit overrides

系统 SHALL 支持使用统一运行时根目录和各存储专用环境变量覆盖默认路径，且测试环境 SHALL 继续使用隔离的临时目录。

#### Scenario: Unified root controls local storage

- **WHEN** 启动本地开发或 POC profile 并设置 `NEXUM_RUNTIME_ROOT`
- **THEN** 未单独覆盖的数据库、Skill、工作区版本包、工作区和日志路径均从该根目录解析

#### Scenario: Dedicated storage override wins

- **WHEN** 同时设置 `NEXUM_RUNTIME_ROOT` 和某个存储专用路径变量
- **THEN** 对应存储使用专用路径，其余未覆盖存储继续使用统一根目录

#### Scenario: Test storage remains isolated

- **WHEN** 启动测试 profile
- **THEN** 测试文件存储使用临时目录，不读写开发或 POC 的项目根目录 `runtime/`
