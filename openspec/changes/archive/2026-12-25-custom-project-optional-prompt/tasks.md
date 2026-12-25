# Tasks

## 1. 允许自定义项目省略 Prompt

- [x] 1.1 先为前端、后端和会话链路补充“自定义 + Git + 无 Prompt”失败测试，确认失败原因是当前 Prompt 必选约束；再实现数据库快照字段可空、自定义组合可选 Prompt、无 Prompt 会话仅保留内置规则、前端 Prompt 可选提示与提交条件，并同步 `apis/project-management.md` 和主规范 delta；验证命令：`cd frontend && npm run test:unit -- --run src/modules/project/components/ProjectCapabilityPicker.spec.ts src/modules/project/pages/ProjectCreatePage.spec.ts`、`cd backend && mvn -q -Dtest=ProjectControllerTest,ProjectTemplateSnapshotTest test`、`openspec validate custom-project-optional-prompt --strict`。

## Workflow follow-up

- 完成实现后运行 OpenSpec 验证、计划一致性审计、代码审查、前后端更广泛测试和逐任务审计。
- 通过所有门禁后标记任务完成、提交并合并到 `develop`，最后归档 OpenSpec change。
