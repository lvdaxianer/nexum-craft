# Tasks

## 1. Nexum npm 升级与需求编排启用

- [x] 1.1 将 `frontend` 与 `nexum-runtime` 的 `nexum-ai` 统一升级到 `1.0.1`，更新两个 lock 文件；在 Runtime 中组合本地 `token-usage` Plugin 与 `nexum-ai/requirement-orchestration` 来源并启用自动 Loop；同步过期版本文档；通过 Runtime/前端类型检查、前端生产构建、后端测试和 delivery smoke 验证升级、子代理协议与需求编排链路

## Workflow follow-up

- 通过 OpenSpec 验证、代码审查、任务审计并提交后，将任务分支合并回 `develop`。
- 完成最终审计后归档本变更并验证归档结果。
