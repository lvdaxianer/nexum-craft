# Tasks

## 1. Nexum 依赖升级

- [x] 1.1 将 `frontend` 与 `nexum-runtime` 的 `nexum-ai` 精确版本统一为 `1.3.5`，更新两个 `package-lock.json` 与当前部署文档中的版本说明，并验证两个模块的 `npm ls nexum-ai --depth=0`、Runtime 单元测试、前端单元测试、前端类型检查和生产构建全部通过。

## Workflow follow-up

- 任务通过计划一致性审计、代码审查、领域审查和 per-task audit 后，标记任务完成并创建原子提交。
- 将 task 分支合并回 `develop`，完成 worktree closure gate，执行最终审计并归档 OpenSpec change。
