# Tasks

## 1. 模型管理前端闭环

- [x] 1.1 扩展模型类型与 Pinia Mock store，完成按类型唯一默认、默认模型保护、模型新增/编辑/删除/启停规则，并实现模型管理页面、卡片列表、筛选工具栏、右侧新增/编辑 `ElDrawer` 表单和删除确认交互；补充覆盖核心状态与页面操作的 Vitest 测试，并通过 `npm run test:unit -- --run`、`npm run typecheck` 和 `npm run build` 验证。

## Implementation boundary and dispatch plan

- Module-oriented agent name: Model Management UI Agent。
- Owned responsibility: `marketplace` 模型 store、模型管理页面、模型表单抽屉、相关测试和必要样式。
- Allowed files: `frontend/src/modules/marketplace/**`。
- Out of scope: Spring Boot Controller、数据库、真实模型连通性、项目级模型授权和其他市场页面。
- Dependencies: 现有 Vue 3、Pinia、Element Plus、Vitest 配置和平台样式变量。
- Focused verification: `npm run test:unit -- --run src/modules/marketplace/pages/MarketplacePages.spec.ts`。
- Broader verification: `npm run test:unit -- --run`、`npm run typecheck`、`npm run build`。
- Handoff evidence: 模型管理页面测试、类型检查、构建输出和变更 diff。

## Workflow follow-up

- 完成代码审查、交互规范检查、TDD 验证和 per-task audit 后，将本任务标记完成并提交。
- 将任务分支合并回 `develop`，完成最终审计后归档 OpenSpec change。
