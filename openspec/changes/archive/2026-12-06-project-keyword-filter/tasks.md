# Tasks

## 1. 项目列表关键字筛选

- [x] 1.1 在 `frontend/src/modules/project/pages/ProjectListPage.vue` 增加基于 `?like=` 的项目名称筛选、URL 双向同步、无结果空状态和清除入口，并在 `frontend/src/modules/project/pages/ProjectListPage.spec.ts` 以 TDD 覆盖 URL 初始化、名称匹配、归档筛选叠加、清空和无结果场景；任务边界仅允许修改项目列表页、对应测试及本变更 OpenSpec 文件，后端接口、项目 store 和其它页面不在范围内；由于改动集中在同一页面且无需安全并行拆分，采用主代理直接执行，focused 验证为 `npm run test:unit -- --run src/modules/project/pages/ProjectListPage.spec.ts`，broader 验证为 `npm run test:unit`、`npm run typecheck`、`npm run build`、`openspec validate project-keyword-filter --strict`，交付证据为测试输出、完整 diff 和 OpenSpec 校验结果。

## Workflow follow-up

- 完成 focused/broader verification、计划一致性审计、前端交互规范审查和 code-review-spec 审查后，再标记任务完成并提交。
- 归档 OpenSpec change，并确认 `develop` 包含最终合并结果。
