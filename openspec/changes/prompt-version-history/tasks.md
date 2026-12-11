# Tasks

## 1. Prompt 版本历史后端查询

- [x] 1.1 先为版本分页列表、单版本详情、平台隔离、逻辑删除保护和缺失版本错误补充 `PromptResourceServiceTest` 与 `PromptControllerTest` 失败测试；运行 `mvn -q -f backend/pom.xml -Dtest=PromptResourceServiceTest,PromptControllerTest test`，确认新增断言在实现前失败。
- [x] 1.2 实现版本仓储分页查询、摘要/详情响应模型、服务层平台与逻辑删除校验及 `GET /api/v1/prompts/{id}/versions`、`GET /api/v1/prompts/{id}/versions/{version}`；运行上述后端聚焦测试确认通过，并保持 V27 → V28 迁移不变。
- [x] 1.3 更新 `apis/prompt-marketplace.md`，补充两个 GET 路由的参数、分页响应、详情响应和 `PROMPT_NOT_FOUND` 错误示例；运行接口文档覆盖检查并确认文档与 Controller 路由一致。
- [x] 1.4 完成后端任务审查、格式化和更广泛验证；运行 `mvn -q -f backend/pom.xml test`，确认无回归后通过后端可靠性、REST 文档和代码审查门禁。

## 2. Prompt 版本历史前端交互

- [x] 2.1 先为 API 规范化、store 列表/详情状态、卡片入口、抽屉列表到详情切换、返回、空态、错误重试和重复点击保护补充 Vitest 失败测试；运行对应 `npm run test:unit -- ...`，确认实现前失败。
- [x] 2.2 实现 Prompt 版本类型、API 请求、Pinia store 的按资源 ID状态管理，并复用 stable Prompt ID 事件；运行 API、store 和页面聚焦测试确认通过。
- [x] 2.3 使用 Element Plus `ElDrawer`、`ElButton`、`ElEmpty` 及现有反馈组件实现多版本列表与同抽屉详情视图；补齐加载、空、错、重试、关闭和响应式交互；运行前端测试和 `npm run build` 确认通过。
- [x] 2.4 完成前端交互审查、可访问性和组件库使用检查，确认没有自定义抽屉/弹窗或不稳定实体透传；运行前端全量单测确认无回归。

## 3. 集成与交付验证

- [ ] 3.1 对照 proposal、specs、design 和本任务清单执行 OpenSpec 一致性审计，确认所有需求场景均有实现和测试证据。
- [ ] 3.2 执行后端与前端全量验证、OpenSpec 严格校验、REST API 文档覆盖、代码审查和项目卫生检查，确认任务分支干净并可合并。

## Workflow follow-up

- 每个实现任务通过 RED、GREEN、审查和单任务审计后单独提交，并合并回 `develop`。
- 所有任务完成后归档 `prompt-version-history` OpenSpec change，并在集成分支复核最终状态。
