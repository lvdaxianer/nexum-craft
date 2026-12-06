# Tasks

## 1. 持久化与 blob 存储基础

- [x] 1.1 [存储基础模块] 创建 workspace version、manifest、blob index、sync outbox 的 Flyway migration、JPA 模型和仓储；范围限于 `backend/src/main/java/com/nexumcraft/platform/workspace`、`backend/src/main/resources/db/migration`，不实现 Controller、前端或同步 worker；依赖现有 workspace schema；验证 migration version test、repository persistence test 和 `mvn -q -Dtest='*WorkspaceVersion*' test`。
- [ ] 1.2 [blob provider 模块] 增加 `WorkspaceBlobStore` 端口、dinghai 实现、workspace-versions bucket 配置、hash object key 和 GC 查询/服务；不得改动现有 SkillFileStorage 或 WorkspaceSnapshot 行为；依赖 1.1；验证 local provider store/open/exists/delete、同 hash 幂等和 GC 宽限期测试，并通过 `mvn -q -Dtest='*WorkspaceBlob*' test`。

## 2. 异步同步与 checkpoint

- [ ] 2.1 [同步流水线模块] 为上传、保存、Agent 任务完成和定时对账接入 outbox，增加 worker、重试/过期 claim、scope 串行 checkpoint manifest 生成，并覆盖删除传播、无变化跳过和大文件排除；不得实现 manual 版本 API；依赖第 1 组；验证同步服务测试覆盖成功、失败、重试、幂等和并发场景，并通过 workspace 相关后端测试。
- [ ] 2.2 [同步 API 模块] 提供 `GET /api/v1/workspaces/{workspaceId}/sync-status` 与 `POST .../sync-retry`，完成统一响应契约、platform/workspace 权限边界和 `apis/workspace-management.md` 文档；验证跨平台安全 404、失败状态常驻和重试恢复，并运行 API contract、focused test 和模块文档检查。

## 3. 版本生命周期 API

- [ ] 3.1 [版本生命周期模块] 实现基线自动创建、manual 版本生成、列表、详情 manifest 分页、NO_CHANGES、版本上限/手动淘汰/自动轮转、manual 删除和 baseline 不可变；不得实现 diff 内容接口或前端；依赖第 2 组的 manifest builder；验证 `VERSION_LIMIT_REACHED`、baseline、删除和跨平台边界测试。
- [ ] 3.2 [版本恢复模块] 实现 manual 版本恢复、`snapshotCurrent` 安全快照、未保存变化覆盖提示所需响应字段、outbox 触发和失败不半恢复；更新 `apis/workspace-management.md` 的完整 endpoint sections；验证恢复成功/失败原子性、并发 scope 锁和 API contract 测试。

## 4. Diff API

- [ ] 4.1 [差异模块] 实现任意版本/当前工作副本的 manifest 文件级 diff、分页、文本判定、行数统计、二进制/超大文件标记和单文件内容接口；复用项目已有 diff viewer 契约，不引入新的 diff 库；依赖第 3 组；验证新增/修改/删除、大小变化、binary、truncated、路径边界和请求参数校验测试，并更新 API 文档。

## 5. 灾备恢复

- [ ] 5.1 [灾备恢复模块] 实现 `POST /api/v1/workspaces/{workspaceId}/recover`、缺失/空目录检测、临时目录全量准备、内容校验、原子切换、RECOVERING 状态和可重试失败；不得改变现有 WorkspaceSnapshot 恢复语义；依赖第 2 组 checkpoint；验证磁盘目录缺失、存储不可用、半恢复防护、幂等和跨平台边界测试，并更新 API 文档。
- [ ] 5.2 [部署与运维模块] 增加启动恢复检查、同步/GC 配置说明、独立存储部署前提和 RPO 运维文档；验证配置绑定、生产部署文档命令/键名与实现一致，并完成 secrets/artifacts 检查。

## 6. 前端工作区体验

- [ ] 6.1 [workspace 资源面板] 扩展资源抽屉中的 references/artifacts 同步状态、轮询、失败重试、版本入口和 RPO 提示；git 卡片明确不参与版本；依赖后端同步 API；验证可见性轮询暂停、增量 scope 合并、aria-live 和 loading/error 状态的 Vue 单测。
- [ ] 6.2 [版本时间线与差异页面] 实现 LIVE 卡片、版本列表/分页、生成/淘汰/删除/恢复确认、diff 双选择器、文件清单与 dinghai-diff-viewer 行级渲染；使用 AbortController 取消过期 diff 请求；依赖版本和 diff API；验证空状态、竞态、破坏性确认、超限提示和响应式交互的 Vue 单测与 typecheck/build。

## 7. 集成验收

- [ ] 7.1 [端到端验收模块] 覆盖文档第 12 节的非 Git 版本、上限淘汰、本地目录删除恢复、dinghai 故障重试和跨平台安全 404 验收路径；运行后端全量 `mvn test`、前端 `npm run test:unit`、`npm run typecheck`、`npm run build`，并记录结果。
- [ ] 7.2 [计划一致性与审计模块] 对完整 diff 执行 OpenSpec validate/verify、plan-implementation consistency audit、code-review-spec、backend/frontend/API/logging 适用规则审查和最终 per-task/final audit；修复所有发现后再标记任务完成并归档 change。

## Workflow follow-up

- 每个任务在自己的 `features/✅CHG-058-T1...` 分支和 worktree 中执行，逐项通过 RED/GREEN、broader verification、审计和 commit gate 后合并回 `develop`。
- 所有任务完成后运行 `openspec validate workspace-versioning-and-recovery --strict`，执行 archive，并在 `develop` 上确认所有任务分支已合并且 checkout clean。
