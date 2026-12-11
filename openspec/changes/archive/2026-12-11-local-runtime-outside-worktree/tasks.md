# Tasks

## 1. 本地运行时配置

- [x] 1.1 新增配置回归测试，验证 dev、poc 和公共日志路径使用 `NEXUM_RUNTIME_ROOT`，独立路径变量优先，test profile 仍使用临时目录；运行对应测试确认先失败再通过。
- [x] 1.2 修改 Spring Boot 配置，将本地数据库、Skill、工作区版本包、工作区和日志默认路径统一到根目录 `runtime/`，并保持 prod 的必填存储配置；运行完整后端测试和构建。

## 2. 仓库卫生与迁移说明

- [x] 2.1 更新 `.gitignore` 托管块、`.env.example`、README 和运维文档，明确 `runtime/` 不提交、启动目录和 `NEXUM_RUNTIME_ROOT` 覆盖方式；使用 `git check-ignore` 验证示例运行文件被忽略。
- [x] 2.2 将当前主项目已有 `backend/runtime` 本地数据复制到根目录 `runtime/`，验证迁移后的对象文件按原 object key 位于根目录存储，且新配置启动时不再使用 worktree 路径；保留无法恢复的缺失对象并记录需要重新上传。

## Workflow follow-up

- 完成计划一致性审计、代码审查、后端可靠性与项目卫生检查。
- 归档 OpenSpec change，合并到 `develop` 并验证远端同步。
