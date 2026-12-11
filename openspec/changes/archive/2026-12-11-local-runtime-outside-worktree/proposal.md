# Proposal

## Why

开发环境把 Skill、工作区版本包和运行数据默认写入后端进程工作目录下的 `runtime/`。当后端从 Git worktree 启动或 worktree 被清理时，这些未纳入 Git 的运行文件会随目录一起丢失，数据库仍保留元数据，最终导致已上传的 Skill 被判定为无效。

## What Changes

- 为本地运行时数据引入统一的 `NEXUM_RUNTIME_ROOT` 根目录配置，Maven 启动时默认解析为相对 `backend/` 的 `../runtime`。
- 将开发和 POC profile 的本地数据库、Skill 文件、工作区版本包、工作区与日志默认指向项目根目录的 `runtime/` 子目录。
- 保留各独立存储环境变量的覆盖能力，生产 profile 继续要求显式注入持久化路径。
- 将项目根目录 `runtime/` 加入仓库忽略规则，禁止本地运行数据进入 Git。
- 更新本地启动文档和环境变量模板，明确运行目录迁移方式。

## Capabilities

### New Capabilities

- `platform/local-runtime-storage`: 本地运行时文件使用项目根目录下、受 Git 忽略保护的持久化目录，并支持统一根目录覆盖。

### Modified Capabilities

无。

## Impact

- 影响 Spring Boot 的开发、POC、日志和本地文件存储配置。
- 影响 README、`.env.example`、运维说明和项目 `.gitignore`。
- 不修改生产对象存储协议、数据库表结构或对外 API。
