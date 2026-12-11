# Tasks

## 1. 模板会话能力编排

- [x] 1.1 【模块：Session/Runtime Bridge】在不新增对外 Controller 的前提下，修正 Runtime 会话请求使用 `sessionPrompt`，新增 Skill 注册与 Session Skill PUT 启用适配，并把项目创建、失败重试和首次进入工作区统一到同一套 Prompt/Skill 对账流程；先为 HTTP Gateway 和编排服务补充模板 Prompt、单 Skill、多 Skill、无 Skill、已有会话恢复、重复重试及部分失败的失败测试，再实现最小改动。允许修改 `backend/src/main/java/com/nexumcraft/platform/session/**`、`backend/src/main/java/com/nexumcraft/platform/project/service/**`、`backend/src/main/java/com/nexumcraft/platform/workspace/service/**` 及对应测试和本变更 OpenSpec 文件；不修改前端、Runtime npm 包、数据库表结构或无关冲突处理。验证：对应 focused tests 先以预期断言 RED，再 GREEN；随后运行后端相关测试、OpenSpec 严格校验，并用本地 Runtime API 验证注册 Skill 列表、Session Skill 列表和持久化 `sessionPrompt`。

## Workflow follow-up

- 完成代码评审、后端可靠性检查、计划一致性审计、逐任务 closeout audit 后，标记本任务完成并提交。
- 将任务分支以 `--no-ff` 合并回 `develop`，通过最终验收后归档本 OpenSpec change。
