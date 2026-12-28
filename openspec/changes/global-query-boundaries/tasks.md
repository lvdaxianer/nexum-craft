# Tasks

## 1. 全仓库查询边界基线

- [x] 1.1 在 `backend/src/test/java/com/nexumcraft/platform/query/QueryBoundaryInventoryTest.java` 建立可维护的边界清单测试/扫描规则，覆盖服务列表映射中的 repository、对象存储和远程 gateway 调用，并验证项目、工作区、会话、提示词、场景模板、Dashboard、资料和版本模块的目标方法已登记。
- [x] 1.2 为当前页关联查询新增固定查询次数的 service 单元测试骨架，至少覆盖空页直接返回、单条和多条结果查询次数不随条数增长、跨平台关联不混入；运行 `cd backend && mvn -q -Dtest='*QueryBoundary*' test` 验证基线测试可执行。
- [x] 1.3 建立 `docs/superpowers/specs/2026-12-28-global-query-boundaries-design.md` 与 `docs/superpowers/plans/2026-12-28-global-query-boundaries.md`，记录每个模块的卡片/summary/detail/options/history 边界、预计路由、文件和验证命令；运行 `openspec validate global-query-boundaries --strict` 验证 OpenSpec 资产。

## 2. 工作区列表、关联批量与详情惰性加载

- [ ] 2.1 修改 `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceManagementService.java`、`WorkspaceController.java`、`WorkspaceRepository.java`、`WorkspaceTaskRepository.java` 及响应 DTO：列表先分页读工作区，再按当前页 ID 批量读取项目和任务，使用 Map 组装 `WorkspaceCardResponse`；详情继续返回路径和任务详情。
- [ ] 2.2 为工作区卡片和详情补充 `backend/src/test/java/com/nexumcraft/platform/workspace/service/WorkspaceManagementServiceTest.java`、`WorkspaceControllerTest.java` 的空页、查询次数、权限范围和详情字段测试，运行 `cd backend && mvn -q -Dtest='WorkspaceManagementServiceTest,WorkspaceControllerTest' test` 验证通过。
- [ ] 2.3 修改 `frontend/src/modules/workspace/api.ts`、workspace store、`WorkspaceListPage.vue`、`WorkspaceCard.vue`、`WorkspaceDrawer.vue` 及 mock handlers：卡片只消费轻量字段，抽屉打开才请求 detail，并提供局部 loading/error/retry；运行对应 Vitest 文件和 `npm run typecheck` 验证交互与类型。
- [ ] 2.4 更新 workspace API 文档并执行 `backend` workspace controller contract tests，确认列表、详情、错误 envelope 和分页元数据一致。

## 3. 会话列表标签批量与运行时惰性加载

- [ ] 3.1 修改 `ConversationSessionService.java`、`ConversationSessionTagRepository.java`、`ConversationTagRepository.java` 和会话响应 DTO：列表收集当前页 session IDs，一次批量读取关系与标签后内存组装，移除 `toResponse` 循环内查询。
- [ ] 3.2 在 `ConversationSessionServiceTest.java`、`ConversationSessionControllerTest.java`、`ConversationSessionControllerContractTest.java` 增加空页、1/多会话 query-count、owner/platform scope 和列表不包含运行时正文的 RED/GREEN 测试；运行 `cd backend && mvn -q -Dtest='ConversationSessionServiceTest,ConversationSessionControllerTest,ConversationSessionControllerContractTest' test`。
- [ ] 3.3 修改 `frontend/src/modules/session/api.ts`、`stores/session.store.ts`、`SessionListPane.vue`、`SessionWorkbenchPage.vue` 及相关 mock：列表仅加载卡片/标签，进入会话后按 ID 加载运行时与消息，切换会话忽略过期响应并支持局部重试；运行 session store/list/workbench Vitest 和 `npm run typecheck`。
- [ ] 3.4 更新会话 API 文档与 contract fixture，验证真实 transport、mock transport 和统一 envelope 同步。

## 4. 提示词与场景模板分层读取

- [ ] 4.1 修改 `PromptResourceService.java`、`PromptController.java`、`PromptResourceRepository.java`、`PromptVersionRepository.java` 和 prompt DTO：列表返回卡片/预览，当前版本批量或受控读取，完整 `content` 迁移到 detail/edit 读取；同步 `PromptResourceServiceTest.java`、`PromptControllerTest.java`。
- [ ] 4.2 修改 `frontend/src/modules/marketplace/prompt-api.ts`、`prompt.store.ts`、`PromptMarketplacePage.vue`、`PromptResourceCard.vue`、`PromptEditDrawer.vue` 和 mock：编辑抽屉打开才加载正文，卡片不依赖完整 content；运行 prompt API/store/page/action Vitest 和 `npm run typecheck`。
- [ ] 4.3 修改 `ScenarioTemplateService.java`、`ScenarioTemplateController.java`、`ScenarioTemplateSkillRepository.java`、相关 prompt/skill/version repositories：模板列表批量装配技能、prompt、版本和可用性摘要，移除列表循环中的 repository/object-storage 调用；options/detail/history 保持独立。
- [ ] 4.4 在 `ScenarioTemplateControllerTest.java`、`ScenarioTemplateVersionServiceTest.java`、frontend scenario-template API/store/page/form/history specs 中覆盖空页、固定查询次数、options 惰性加载、详情失败重试和版本历史不提前加载；运行对应 backend/frontend 测试。

## 5. Dashboard 独立资源与数据库分页

- [ ] 5.1 修改 `DashboardQueryService.java`、`DashboardController.java` 和 `AuditLogRepository.java`/项目工作区 repositories：`projects()`、`activities()` 使用数据库分页、稳定排序和范围过滤，`stats()` 使用受控聚合，删除全量加载后内存 `slice`。
- [ ] 5.2 更新 `DashboardQueryServiceTest.java`、`DashboardControllerTest.java` 的大数据分页、空平台、固定 query-count 和 envelope 测试；运行 `cd backend && mvn -q -Dtest='DashboardQueryServiceTest,DashboardControllerTest' test`。
- [ ] 5.3 保持 `frontend/src/modules/dashboard/api.ts`、`stores/dashboard.store.ts`、`pages/DashboardPage.vue` 的 stats/projects/activities 独立 loading/error/retry，补充过期响应和单区域刷新测试；运行 dashboard Vitest、`npm run typecheck` 和 `npm run build`。

## 6. 项目 options 与剩余页面入口治理

- [ ] 6.1 在 `ProjectController.java`、项目 query service/repository 和 `frontend/src/modules/project/api.ts`、`project.store.ts` 增加轻量 `/projects/options` 读取，保持项目卡片列表不加载 options 之外的详情；补充 backend/frontend contract tests。
- [ ] 6.2 修改 `frontend/src/modules/audit/pages/TokenUsagePage.vue`、token usage store/API，使项目筛选器只在首次打开或显式需要时加载 options，失败只影响筛选器并可重试；运行 `TokenUsagePage.spec.ts`、`token-usage.store.spec.ts` 和 `npm run typecheck`。
- [ ] 6.3 复查组织、模型、技能、审计和资源广场列表，只有存在 N+1、无界查询或详情提前加载证据的入口才改动；将“已验证无需拆分”的结果记录到查询边界设计文档，并运行相关模块现有测试防止无范围重构。

## 7. 资料搜索、版本 manifest 与 diff 查询边界

- [ ] 7.1 修改 `ProjectMaterialService.java`、`ProjectMaterialRepository.java` 和 `ProjectMaterialController.java`，将 `searchForAi` 的无界全量查询改为数据库分页或明确上界，并保持 AI 搜索返回语义；更新 `ProjectMaterialServiceTest.java`、`ProjectMaterialControllerTest.java`。
- [ ] 7.2 修改 `WorkspaceVersionManifestStore.java`、`WorkspaceVersionFileRepository.java`、`WorkspaceBlobObjectRepository.java` 和相关 DTO，使 manifest 当前页的 blob 元数据批量读取，空页不查 blob，文件正文延迟到单文件 diff；更新 `WorkspaceDiffService.java` 与 `WorkspaceDiffServiceTest.java`。
- [ ] 7.3 修改 `frontend/src/modules/project-material/api.ts`、store、`ProjectMaterialLibraryPage.vue`、`MaterialDetailDrawer.vue` 和 `frontend/src/modules/workspace` 版本/diff API、store、组件：列表只读摘要，打开详情/单文件 diff 才读正文，保持分页和局部重试；运行 project-material/workspace Vitest 与 backend 版本测试。
- [ ] 7.4 更新资料、manifest、diff REST 文档与 contract tests，验证文件内容大小/二进制/截断标记和平台边界不回归。

## 8. 全链路查询边界回归与文档

- [ ] 8.1 为所有改造模块补齐固定查询次数矩阵：空页、1 条、当前页最大条数、跨平台关联、详情关闭；运行 `cd backend && mvn -q test` 并保存失败诊断和通过结果。
- [ ] 8.2 为所有改造页面补齐列表首屏、独立 summary、打开详情、详情失败重试、快速切换过期响应和窄屏/键盘可操作测试；运行 `cd frontend && npm run test:unit && npm run typecheck && npm run build`。
- [ ] 8.3 运行 REST API 文档检查，确保新增/修改 Controller 都在 `docs/product/02-domain-model-and-api.md` 或对应 API 文档中描述路径、参数、响应和错误；运行 `openspec validate global-query-boundaries --strict`。

## 9. 审计、合并与 OpenSpec 归档

- [ ] 9.1 对每个任务执行计划-实现一致性审计、code-review-spec、backend/frontend domain gates、project-hygiene secret/artifact 检查和相关测试，修复所有 findings 后再标记任务完成。
- [ ] 9.2 在 `tasks.md` 中仅将已经通过本组测试、文档和审计的任务标为 `[x]`，每组提交一条符合项目格式的 commit 并合并回 `develop`；每次合并后验证 `git merge-base --is-ancestor` 和集成分支全量测试。
- [ ] 9.3 在所有任务合并后运行后端、前端、OpenSpec strict、API 文档和最终查询循环扫描，确认列表映射循环没有 repository/remote 调用、卡片不带详情正文、详情仅按需加载；通过后归档 `global-query-boundaries` 并验证归档 spec。

## Workflow follow-up

- 每个任务都从更新后的 `develop` 创建符合 `features/✅CHG-032-Tn--中文任务名` 规范的独立 worktree，完成审核后合并并清理。
- 最终任务完成后执行 `openspec archive global-query-boundaries`，随后在 `develop` 上验证归档结果和工作树干净。
