# Parallel Session Focus Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 提供跨项目会话与快速会话的有界（最多 10 个）常驻监控小卡片与原生聊天抽屉（分层缓存、受控 SSE），并整改工作区文件树深目录不可读问题。

**Architecture:** Spring 聚合两来源活动会话候选，服务端非阻塞并发读取 Runtime `/state` 并用短 TTL 缓存与快照降级输出 `GET /api/v1/session-monitors`；前端在 `PlatformLayout` 挂载跨路由常驻的 `SessionFocusDock`（小卡片 + 非模态自定义 dock 抽屉外壳 + 100% 复用 `AgentChatSurface`），用纯 TS `progress-hub` 控制 `subscribeEvents` 预算（全局 SSE ≤4）与热槽（2 个常驻 DOM）/KeepAlive 温缓存互斥。文件树通过纯函数视图模型实现折叠与单链目录合并，不改后端文件 API。

**Tech Stack:** Java 21 / Spring Boot 3 / Spring Data JPA (JPQL constructor + Pageable) / Java `HttpClient.sendAsync` / JUnit 5 + Mockito + MockMvc；Vue 3.5 / TypeScript / Pinia 4 / Element Plus 2.14 / Vitest / Playwright；OpenSpec 1.14。

---

## 任务边界与 Agent 调度记录（各任务 RED 前记录）

| 任务 | 模块代理名 | 执行方式与原因 | 责任与允许文件范围 | 范围外 | 依赖 | 验证命令 | 交接证据 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| T1 (1.1) | `session-monitor-backend` | 主代理直接执行（fallback 原因：每个 OpenSpec 任务绑定独立 worktree 与串行合并门禁；子代理默认 cwd 落在原检出 `/Users/lvdaxianer/workspace/my/project/nexum-craft`，跨 cwd 改文件极易违反「原检出只读」红线，且本任务同时改权限注册表、两个仓储、OpenSpec 与 API 文档共享边界，直接执行更安全可控） | 责任：`GET /api/v1/session-monitors` 全链路、权限策略、2 个仓储批量查询、非阻塞 state 网关、缓存/单飞/降级、`apis/session-management.md`；允许文件：本 Task 1 Files 列表 + `openspec/changes/parallel-session-focus/**` + `docs/superpowers/plans/2026-12-26-parallel-session-focus.md`。涉及公共路由映射：`SessionMonitorController` → 模块 `session-management` → `apis/session-management.md`（覆盖表+完整端点章节） | DB 迁移、前端改动、既有桥接逻辑修改、Runtime 改动、默认环境变量修改 | 无（仅既有实体/表/`AuthenticatedUser`/`ApiAuthorizationPolicyRegistry`） | `mvn -q -Dtest='SessionMonitor*Test,ApiAuthorization*Test,PermissionAuthorizationTest' test`；更广泛 `mvn -q -Dtest='ConversationSession*Test,SessionBinding*Test' test`；`openspec validate parallel-session-focus --strict` | RED/GREEN 命令输出、H2 仓储实测结果、REST 文档自检、计划一致性审计、`code-review-spec` 报告、逐任务审计记录 |
| T2 (2.1) | `workspace-file-tree-ui` | 主代理直接执行（同上：独立 worktree cwd 隔离与单任务串行合并） | 文件树纯视图模型、2 个树组件、编辑器列宽、i18n 键与对应单测/浏览器截图；公共路由：无（纯前端展示） | 后端文件 API、store 删除语义 | develop（T1 已合入即可，逻辑无耦合） | `npm run test:unit -- file-tree-view WorkspaceFileTree WorkspaceEditorBody coding.store`、`npm run typecheck` | 同上门禁证据 + 1280/1440/1920 截图断言 |
| T3 (3.1) | `session-focus-state-core` | 主代理直接执行（同上） | `session-focus` 纯 TS/Pinia Store、SSE 预算调度、缓存偏好与槽位计算及单测 | Vue 页面布局组件、`AppHeader`/`PlatformLayout` 修改 | T1 API 契约（`types.ts` 对齐字段） | `npx vitest run src/modules/session-focus`、`npm run typecheck` | 同上 |
| T4 (4.1) | `session-focus-drawer-ui` | 主代理直接执行（同上） | 会话加载器、抽屉/小卡片/dock/缓存宿主/偏好控件、Layout/Header 挂载、i18n、组件与 E2E 测试 | 后端 Controller/接口变更 | T1 接口契约 + T3 Store/hub/cache manager | 全量 `npm run test:unit`、`npm run typecheck`、`npm run build`、`npx playwright test tests/e2e/session-focus-dock.spec.ts` | 同上 + E2E 与三视口截图 |

---

## Task 1（OpenSpec 1.1）：后端 `/api/v1/session-monitors` 聚合接口

**Branch:** `features/✅CHG-026-T1--会话监控聚合接口`（集成分支 `develop`，worktree `.claude/worktrees/features/✅CHG-026-T1--会话监控聚合接口`）

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/security/ApiAuthorizationPolicyRegistry.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/repository/SessionBindingRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/repository/ConversationSessionRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorModels.java`（若嵌套 record 过多则拆为同包 `SessionMonitorKind.java`、`SessionMonitorStatus.java`、`SessionMonitorCandidate.java`、`RuntimeMonitorSnapshot.java` 小文件，单文件 ≤350 行）
- Create: `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorStateGateway.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/monitor/HttpSessionMonitorStateGateway.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorCache.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/monitor/SessionMonitorService.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/web/SessionMonitorController.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/web/SessionMonitorItemResponse.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/session/web/SessionMonitorPageResponse.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/session/monitor/SessionMonitorServiceTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/session/monitor/HttpSessionMonitorStateGatewayTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/session/web/SessionMonitorControllerContractTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/auth/security/SessionMonitorAuthorizationTest.java`
- Doc: `apis/session-management.md`（覆盖表加 `SessionMonitorController`，新增端点章节，后续章节编号顺延或置于会话同源代理之后）

**契约常量与 DTO（类型一致性约束，后续任务严格按此字段名）：**

```java
public enum SessionMonitorKind { WORKSPACE, QUICK }
public enum SessionMonitorStatus {
    WAITING_APPROVAL(0), WAITING_QUESTION(1), RUNNING(2), FAILED(3), COMPLETED(4), CANCELLED(4), IDLE(5);
}
// SessionMonitorItemResponse 字段：
// key, kind, projectId, workspaceId, conversationSessionId, title, status,
// progressText, pendingCount, taskStartedAt(Instant|null), updatedAt(Instant), lastSequence, stale
// SessionMonitorPageResponse(List<SessionMonitorItemResponse> items, int page, int pageSize, boolean hasNext)
```

- [ ] **Step 1: 写失败测试并确认 RED**

1. `SessionMonitorAuthorizationTest`（纯单测实例化 `ApiAuthorizationPolicyRegistry` + `ApiAuthorizationManager`，构造带 `menu:sessions` 或仅带 `menu:projects` 权限的 `TestingAuthenticationToken`）：
   - GET `/api/v1/session-monitors` 带 `menu:projects` -> `isGranted()` 为 true；
   - 带 `menu:sessions` -> true；两者都无 -> false；匿名 token -> false。
2. `SessionMonitorControllerContractTest`（`@WebMvcTest(SessionMonitorController.class)`，`addFilters=false`，MockBean `SessionMonitorService`）：
   - `GET /api/v1/session-monitors` 默认参数调用 `service.list(actor, 0, 10)`，响应 `$.code="OK"`、`$.data.items`、`$.data.page=0`、`$.data.pageSize=10`、`$.data.hasNext=false`；
   - `?size=11` 或 `?size=0` 或 `?page=-1` -> `400`。
3. `HttpSessionMonitorStateGatewayTest`：启动 JDK `com.sun.net.httpserver.HttpServer` 监听 `127.0.0.1` 随机端口：
   - 返回 `{ "data": { "session": {"status":"running"}, "task": {"status":"running","taskStartedAt":"2026-12-26T10:00:00Z"}, "pendingPermissions": [{"id":"p1"}], "pendingQuestions": [], "goals": [{"status":"active","progress":"已完成索引分析"}], "lastSequence": 42 } }` 时，`fetchState("rt-1").get(...)` 返回非空 `RuntimeMonitorSnapshot` 字段正确（pendingCount=1、sessionStatus="running"、progress 文本非空、lastSequence=42）；
   - `/state` 延迟 2s 时 future 在整体超时（<1.6s）内异常完成；
   - 返回 500 时 future 异常完成而不返回伪造成功状态。
4. `SessionMonitorServiceTest`（Mockito mock 两 Repository 与 `SessionMonitorStateGateway`）：
   - 两个来源候选合并，size=10 时最多返回 10 条且 `hasNext` 正确；
   - `WAITING_APPROVAL` 排在 `RUNNING` 前、`RUNNING` 排在 `COMPLETED` 前，同状态按 `updatedAt` 倒序、同时间按 `key` 稳定；
   - `projectId`/`workspaceId`/`conversationSessionId` 只在对应来源非空；快速会话 `workspaceId` 必须为 null；
   - 一个候选 future 失败（`completedExceptionally(new TimeoutException())`）且存在上次成功快照 -> 该项 `stale=true` 保留且整批正常返回；无历史快照失败候选跳过；其余正常项不受影响；
   - 2.5s TTL 内两次调用只触发一轮 gateway 请求；不同 `actor.id()` 不共享缓存；非管理员调用两 Repository 时 `platformWide=false`、`actorId` 正确传递。
5. `SessionMonitorRepositoryTest`（`@DataJpaTest` 参照现有 `SessionBindingRepositoryTest` 配置）：插入本人/他人项目及归档项目下的 `SessionBinding` 与 `ConversationSession`，验证 `findMonitorCandidates(SessionMonitorCandidateQuery, PageRequest.of(0, 16))` 实际 JPQL 可执行且只返回对应范围（普通用户不含他人项目/快速会话，归档排除，管理员 `platformWide=true` 返回当前平台两类），并验证 `Pageable` LIMIT 生效（构造 18 条候选最多返回 16 条）。
6. 运行确认 RED：

```bash
cd <T1-worktree>/backend
mvn -q -Dtest='SessionMonitor*Test,SessionMonitorAuthorizationTest' test
```

预期：编译失败（新类/方法不存在），证明测试覆盖的是缺失行为。

- [ ] **Step 2: 最小实现 GREEN**

实现要点（所有新方法 ≤20 行、类注释与多行 Javadoc 含 `@author lvdaxianer@yeah.net` `@date 2026-12-26`，if 分支中文注释、参数 >3 封装参数 record、魔法值进 `SessionMonitorConstants`）：
- 公共查询参数 record：`SessionMonitorCandidateQuery(String platformId, UUID actorId, boolean platformWide)`（位于 `session/monitor/`，仓库方法签名统一为 `findMonitorCandidates(@Param("filter") SessionMonitorCandidateQuery filter, Pageable pageable)`，恰好 2 个参数且 SQL 由 `Pageable` 生成 `LIMIT`）。`WorkspaceMonitorCandidate(UUID workspaceId, UUID projectId, String name, String runtimeSessionId, Instant updatedAt)`，`QuickMonitorCandidate(UUID id, String title, String runtimeSessionId, Instant lastMessageAt, Instant updatedAt)`。
- `SessionBindingRepository` 新增（枚举用 JPQL 标准全限定字面量，避免嵌套参数状态值）：
  ```java
  @Query("select new com.nexumcraft.platform.session.monitor.WorkspaceMonitorCandidate("
      + "b.workspaceId, b.projectId, w.name, b.sessionId, b.updatedAt) "
      + "from SessionBinding b join WorkspaceConfiguration w on w.id = b.workspaceId "
      + "join ProjectConfiguration p on p.id = w.projectId "
      + "where b.platformId = :#{#filter.platformId} and w.platformId = :#{#filter.platformId} and p.platformId = :#{#filter.platformId} "
      + "and b.status = com.nexumcraft.platform.session.domain.SessionBindingStatus.ACTIVE "
      + "and w.archived = false and p.archived = false and p.deleted = false "
      + "and (:#{#filter.platformWide} = true or p.ownerId = :#{#filter.actorId}) "
      + "order by b.updatedAt desc, b.id desc")
  List<WorkspaceMonitorCandidate> findMonitorCandidates(
      @Param("filter") SessionMonitorCandidateQuery filter, Pageable pageable);
  ```
  使用 Spring Data SpEL `:#{#filter.field}` 传值最稳妥，并由上面的 H2 `SessionMonitorRepositoryTest` 真实执行验证。
- `ConversationSessionRepository` 同理 `findMonitorCandidates(@Param("filter") SessionMonitorCandidateQuery filter, Pageable pageable)`（2 参数），条件 `s.platformId = :#{#filter.platformId}`、`s.status = com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE`、`(:#{#filter.platformWide} = true or s.ownerId = :#{#filter.actorId})`，`order by coalesce(s.lastMessageAt, s.updatedAt) desc, s.id desc`。
- `HttpSessionMonitorStateGateway`：注入/默认构建 `HttpClient.newBuilder().connectTimeout(Duration.ofMillis(800)).build()`；`Semaphore(8)`；`HttpRequest` `.timeout(Duration.ofMillis(1200)).GET()`；`sendAsync` 后链 `orTimeout(1400, MILLISECONDS)`，`.whenComplete` 用 MDC 快照恢复并 `finally MDC.clear()` 包装释放许可与 DEBUG 日志；错误映射为 `RuntimeMonitorFetchException extends RuntimeException`（携带 `timeout` 标志与 cause）。测试构造器允许注入 `HttpClient`、baseUrl、token、超时参数对象。
- `SessionMonitorService`：`@Service`，`@Transactional(readOnly = true)` 只包住 2 次 DB 查询（事务内绝不调用 HTTP：先在事务方法返回纯 Java 候选列表，事务结束后再在普通方法中并发拉取 Runtime 状态，满足 backend-reliability 事务边界规则——Service 类自身调用事务代理不生效时，将 DB 查询放独立 `@Component SessionMonitorCandidateLoader` 标 `@Transactional(readOnly = true)`，Service 调 loader 后再做 HTTP 聚合，彻底无锁外呼）。
- 缓存 `SessionMonitorCache`：`synchronized` 有界 `LinkedHashMap`（容量 256、TTL 2.5s + 0–400ms `ThreadLocalRandom` 抖动）+ `ConcurrentHashMap` `inFlight` 单飞 + `lastKnownByTarget`（上限 256）快照缓存。
- Controller：薄转发，无日志，调用 `service.list(actor, page, size)`。

- [ ] **Step 3: 运行 GREEN 与既有相关回归**

```bash
mvn -q -Dtest='SessionMonitor*Test,ApiAuthorization*Test,PermissionAuthorizationTest,ConversationSession*Test,SessionBinding*Test' test
```

预期全部通过。

- [ ] **Step 4: 补齐 REST 文档**

在 `apis/session-management.md`：
- 模块职责/基础 URL 表同步提及监控聚合；
- `1.1 Controller / route 覆盖表` 增加 `SessionMonitorController` | `GET /api/v1/session-monitors` | 锚点 | 已覆盖；
- 新增完整端点章节（接口概览、Method/URL、Path 参数=不适用、Query 参数 `page`/`size` 表、Header `Authorization`/`Accept`、Cookie=不适用、requestBody=不适用、成功 200 JSON 完整示例（同时包含 WORKSPACE 与 QUICK 两条示例 item 字段）、全部字段表（类型/必有/nullable/枚举/说明）、失败 400/401/403 表与错误 JSON 示例、Response Header/Cookie、缓存与候选窗口说明、运行降级策略、可运行 `curl -H 'Authorization: Bearer <ACCESS_TOKEN>' 'http://localhost:8080/api/v1/session-monitors?page=0&size=10'` 及对应 JSON 响应）。
- 自查无「待确认」、示例与 DTO 字段一致。

- [ ] **Step 5: 计划一致性审计 + `code-review-spec` + 单任务审计 + 提交合并**

按 `development-workflow` 输出审查报告，修复所有必改项后复跑测试。检查 `git ls-files` 与 staged 列表无构建产物、密钥、`.source_branch`。调用 `commit --style=full`，footer 带 `Refs: OpenSpec parallel-session-focus task 1.1`，提交本任务代码、测试、`apis/session-management.md`、OpenSpec 规划文件（其中 `tasks.md` 的 `1.1` 标记 `[x]`）和本计划文件。合并回 `develop` 并验证 ancestry、删除 worktree 与分支。

---

## Task 2（OpenSpec 2.1）：工作区文件树折叠与深目录整改

**Branch:** `features/✅CHG-026-T2--工作区文件树折叠整改`（从更新后的 `develop` 创建）

**Files:**
- Create: `frontend/src/modules/coding/utils/file-tree-view.ts`
- Create: `frontend/src/modules/coding/utils/file-tree-view.spec.ts`
- Modify: `frontend/src/modules/coding/components/FileTreeNode.vue`
- Modify: `frontend/src/modules/coding/components/WorkspaceFileTree.vue`
- Modify: `frontend/src/modules/coding/components/WorkspaceFileTree.spec.ts`
- Modify: `frontend/src/modules/coding/components/WorkspaceEditorBody.vue`（两处 `minmax(13rem, 16rem)` -> `minmax(15rem, 20rem)`）
- Modify: `frontend/src/i18n/zh.ts`、`frontend/src/i18n/en.ts`（`cd.collapseAllFolders`、`cd.binaryFileTooltip` 等键）
- Check: `frontend/src/modules/coding/stores/coding.store.ts` 的 `deleteNode` 接收字段签名

- [ ] **Step 1: 纯函数 RED**

`file-tree-view.ts` 导出类型与纯函数（函数均写多行中文 JSDoc）：
- `interface FileTreeViewNode { id: string; path: string; name: string; displayName: string; kind: 'folder' | 'file'; binary?: boolean; language?: string; saveStatus?: string; children: FileTreeViewNode[] }`
- `buildCompactFileTree(nodes: FileTreeNode[]): FileTreeViewNode[]`：`folder` 仅含 1 个子节点且该子节点也是 `folder` 时循环合并，标签收集后以 `' / '` 连接；`id`、`path` 取最深目录；`children` 取最深目录子项的递归结果；不改动入参数组/对象。
- `filterFileTreeView(nodes: FileTreeViewNode[], keyword: string): FileTreeViewNode[]`：文件按 `name` 或 `path` 匹配；目录若自身匹配则保留完整子树，否则保留含匹配后代的裁剪子树。
- `collectFolderPaths(nodes: FileTreeViewNode[]): string[]`：返回全部目录 `path`（供搜索临时展开）。
- `findAncestorFolderPaths(path: string): string[]`：由 `'git/a/b/file.ts'` 得 `['git', 'git/a', 'git/a/b']`（按前缀逐级截取，非字符串拼接循环用数组切片 `parts.slice(0, i).join('/')`）。
- `collectVisibleChildPaths(node: FileTreeViewNode): string[]`：子节点 `path` 数组。

测试覆盖：四层单链合并成一行且真实 `path` 为 `git/scene-editor/modules/app`；分叉处停止合并；输入原树未被修改；搜索匹配与无匹配；祖先路径正确。

运行 `npm run test:unit -- file-tree-view` 确认 RED（模块不存在）。

- [ ] **Step 2: 组件测试 RED**

在 `WorkspaceFileTree.spec.ts` 新增/调整用例：
- 未存本地记忆时目录初始收起（`aria-expanded="false"`，深层子节点不挂载），点击目录行后 `aria-expanded="true"` 且子节点渲染，localStorage 对应键写入；
- 组件内挂载前预置 `nexum.fileTree.expanded.ws-1` 恢复展开；
- 「全部收起」按钮清空 localStorage 并收起全部目录（根级行仍在）；
- 搜索关键字自动显示深层匹配文件，清空后恢复搜索前目录展开状态；
- 合并目录 `[data-dir-path="git/nexum-ai-test"]`（若合并）右键新建时 prompt 前缀使用最深真实 `path`；
- 文件行不包含 `.tree-row__badge` 文字徽标，`:title` 含完整路径与二进制说明；
- 视图 map 只把 `nodePath` 传给递归节点（provide/inject 解析视图节点）。

运行现有测试确认新用例 RED（注意：原有「嵌套渲染且 `aiTestRow` 直接存在」断言需改为先点击展开目录或预置展开记忆，原有右键与点击测试同步先展开对应目录再断言，属于行为变更的预期测试调整）。

- [ ] **Step 3: 实现 GREEN**

- `FileTreeNode.vue`：
  - `props: { nodePath: string; depth: number; activeFileId: string }`，通过模块内 `const key = Symbol() as InjectionKey<Map<string, FileTreeViewNode>>`（导出在 `file-tree-view.ts` 或单独 injection key）`inject` 节点 Map 与展开集合/回调；
  - 目录行渲染原生 `<button type="button" class="tree-row is-folder" :aria-expanded="isExpanded" :data-dir-path="node.path" :data-depth="props.depth" :style="{ paddingLeft: rowPaddingLeft }" :title="node.path">`，点击 emit `toggle`（或注入回调 `toggleFolder(node.path)`），右键仍 emit `folderContextmenu`；
  - 文件行保留 `role="button"`、`tabindex="0"`、Enter 键 select、`:data-file-id`、`:data-file-path`、`:class="{ 'is-active': ... }"`，`:title` 与 `:aria-label` 包含路径与二进制说明；图标保持原逻辑（vue `◇`、ts `TS`、binary `B`、其他 `·`），未保存 `•` 保留，`tree-row__delete` 固定宽度与 hover/focus-within 显示；
  - `<ul v-if="node.kind === 'folder' && isExpanded" class="tree-children" role="group">` 遍历 `childPaths` 渲染 `<FileTreeNode :node-path="childPath" :depth="props.depth + 1" :active-file-id="props.activeFileId" />`；
  - 删除目录按钮传视图对应的真实路径/id 由 `WorkspaceFileTree` 组装 `TreeNode` 兼容对象给 `requestDelete`（确认文案显示 `node.path`）。
- `WorkspaceFileTree.vue`：
  - `provide` 视图 Map（由 `computed(() => new Map(viewTree.value...))` 扁平收集所有视图节点路径 -> 节点）与展开状态/切换函数；
  - localStorage 键 `nexum.fileTree.expanded.${props.workspaceId}`（常量前缀 + 安全 JSON 解析，非数组或超长返回空数组），`watch(() => props.workspaceId, reload)`；
  - `visibleExpandedPaths = computed(() => isSearching.value ? new Set(collectFolderPaths(filteredViewTree.value)) : expandedPaths.value)`；
  - `watch(activeFileId, ...)` 有值时把 `findAncestorFolderPaths(activeFile.path)` 并入 `expandedPaths` 并持久化（先找 `activeFile` 对象避免只传路径拼接）；
  - 标题右侧保留 `fileCount` 文本并加 `ElButton link size="small"` 「全部收起」；
  - 根列表渲染 `filteredViewTree` 顶层 `nodePath`；删除确认成功后才从 store 删除（沿用 `requestDelete` 和 `ElMessageBox.confirm`）。
- CSS 常量：`MAX_INDENT_DEPTH = 5`、`INDENT_STEP_PX = 12`、`BASE_PADDING_PX = 8`，`rowPaddingLeft` 计算在 ≤5 层封顶；`.tree-row__name { flex: 1 1 auto; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }`，移除 `.tree-row__badge` 规则，`.tree-children { padding-left: 0; margin: 0; }`。

- [ ] **Step 4: 验证与浏览器实测**

```bash
npm run test:unit -- file-tree-view WorkspaceFileTree WorkspaceEditorBody coding.store SessionModePage
npm run typecheck
npm run build
```

在 T2 worktree 安装隔离依赖（`npm ci --prefer-offline --no-audit --no-fund`，写在自己的 worktree `node_modules`，不碰原检出 `node_modules`），跑 Vitest 与 build；用 Playwright 挂载含 `git/scene-editor/modules/app/src/assets/icons/` 多层链 + 10 个长哈希二进制文件的 fixture（或直接渲染组件测试页面）在 1280/1440/1920 截图并断言无「二进制」文字徽标、无横向溢出。

- [ ] **Step 5: 审计、提交与合并**

`code-review-spec` 检查修改 diff（新增方法 ≤20 行、中文多行 JSDoc、`@author` 与 `@date`、无魔法值、布尔命名、无未用 import）。审计通过后 `tasks.md` 仅标记 `2.1` 为 `[x]`，以 `commit --style=full` 原子提交并 `Refs: OpenSpec parallel-session-focus task 2.1`，合并回 `develop` 清理 worktree。

---

## Task 3（OpenSpec 3.1）：会话监控 Store、订阅调度与缓存模型

**Branch:** `features/✅CHG-026-T3--会话监控状态与订阅调度`（从更新后的 `develop` 创建；`npm ci` 独立安装依赖）

**Files:**
- Create: `frontend/src/modules/session-focus/constants.ts`
- Create: `frontend/src/modules/session-focus/types.ts`
- Create: `frontend/src/modules/session-focus/api.ts`
- Create: `frontend/src/modules/session-focus/cache-preference.ts`
- Create: `frontend/src/modules/session-focus/monitor.store.ts`
- Create: `frontend/src/modules/session-focus/progress-hub.ts`
- Create: `frontend/src/modules/session-focus/chat-cache-manager.ts`
- Test: 对应同名 `*.spec.ts`（全部使用 Vitest，无真实网络与长定时器）

- [ ] **Step 1: 写失败测试（RED）**

- `types.spec.ts`：`formatFocusTarget({ kind: 'workspace', workspaceId: uuid })` 得 `'workspace:<uuid>'`，`parseFocusTarget` 对非法 UUID、未知前缀、多余斜杠、空串、`drawer` 值返回 `undefined`；往返 parse/format 一致；`buildTargetFromMonitorItem(item)` 对 `WORKSPACE` 产出 workspaceId、`QUICK` 产出 conversationSessionId。
- `cache-preference.spec.ts`：未配置时默认 `10`；localStorage 非法值/0/99 回退或夹紧规则明确（读取非法非数字回退 10，数字越界夹紧 2–20）；`setChatCacheLimit(4)` 写 localStorage 并触发订阅回调，`setChatCacheLimit(1)` 收敛到 2；收起状态偏好独立持久化。
- `monitor.store.spec.ts`（mock `listSessionMonitors` 与假定时器）：
  - `start()` 拉 `page=0,size=10` 并只在可见状态每 5s 触发一次；`visibilityState` hidden 时推进 20s 不再调用，恢复 visible 立即拉一次；
  - 两次返回中某一行字段未变时该行对象引用 `===` 第一次对象，变化行引用更新且按新优先级顺序排列；响应慢 1s 时 `items` 数组与旧行保持挂载（不置空）；
  - 乱序响应：后发请求先 resolve，旧请求后 resolve 不覆盖新数据；
  - 请求 reject 后保留旧 `items`，退避间隔依次 10s、20s、最大 30s；`reset()` 后 timer 与列表清空且不再轮询。
- `progress-hub.spec.ts`（mock adapter `subscribeEvents` 返回可控 AsyncGenerator）：
  - 当前聊天经 `wrapAdapterWithTap` 转发给 ChatSurface 消费的同时 hub 收到 `tool.request` 并更新对应行 `progressText`（如 `正在执行 bash：git push`），且只调用一次底层 `subscribeEvents`；
  - `connectedChatCount` 为 2 时后台最多启动 2 条 `subscribeEvents`；外部 `connectedChatCount` 增至 4 时低优后台流收到 abort 信号，总活动流 ≤4；
  - `run.settled` 把对应项状态映射为 `completed`（或 result 对应终态）并结束该后台流；`permission.requested` 映射为 `waiting_approval` 并触发一次快照刷新回调；
  - `onGap` 被调用时触发快照重载且不丢游标；`dispose()` 后全部迭代器停止、不再更新状态；`AbortError` 不触发错误上报。
- `chat-cache-manager.spec.ts`：前 2 个 `open` 自动进热槽，第 3 个进温槽不挤热槽；`pinToHot` 把温目标放到队首并裁热尾到 2；`unpinFromHot` 移出后当前打开目标转为温槽；`activeWarmKey` 计算结果与 `hotTargetKeys` 无交集；`closeDrawer` 时 `activeWarmKey` 为 `null` 而热列表不变；`warmKeepAliveMax = max(1, cacheLimit - hotCount)`。

运行 `npx vitest run src/modules/session-focus` 确认全部因模块不存在 RED。

- [ ] **Step 2: 最小实现 GREEN**

实现上述文件，遵循常量集中、纯函数无副作用、JSDoc 多行、方法 ≤20 行、文件 ≤350 行。事件类型使用 `NexumEvent`（来自 `nexum-ai/chat-surface`），数据读取用类型收窄 helper（`isRecord` 守卫后再取 `data.toolName` 等，禁止 any）。`progress-hub` 后台迭代循环写在专用私有异步方法中（≤20 行，通过拆 `consumeStream` 与 `handleEvent` 保证），在 `try/catch` 中只捕获 `error` 并判断 `isAbortError(error) || signal.aborted`（判断函数 `error instanceof DOMException && error.name === 'AbortError'` 或字符串名检查），其他错误通知 store 做快照刷新而不循环刷屏重连（失败后停止该后台流并交给 5s 快照，避免无界重连风暴）。

- [ ] **Step 3: 运行 GREEN 与类型检查**

```bash
npx vitest run src/modules/session-focus
npm run typecheck
```

全绿后做计划一致性审计与 `code-review-spec`（TS 函数 ≤20 行、文件 ≤350 行、无未用变量/导入、JSDoc 格式与作者日期），通过后将 `tasks.md` 仅 `3.1` 标 `[x]`，`commit --style=full` 提交（footer `Refs: OpenSpec parallel-session-focus task 3.1`）并合并回 `develop`、清理 worktree。

---

## Task 4（OpenSpec 4.1）：联动小卡片、原生聊天抽屉与缓存接入

**Branch:** `features/✅CHG-026-T4--会话小卡片与原生聊天抽屉`（从包含 T3 的 `develop` 创建；独立 `npm ci`）

**Files:**
- Create: `frontend/src/modules/session/quick-session-adapter.ts`（导出 `withQuickSessionAutoTitle`，从 `SessionChatPane.vue` 平移逻辑）
- Modify: `frontend/src/modules/session/components/SessionChatPane.vue`（改为 import 该公共函数）
- Create: `frontend/src/modules/session-focus/chat-session-loader.ts`（两类目标加载、Skill 同步、工作区源准备防重、快速会话 adapter 包装、归档/错误类型）
- Create: `frontend/src/modules/session-focus/components/SessionFocusChatView.vue`
- Create: `frontend/src/modules/session-focus/components/SessionFocusChatHost.vue`
- Create: `frontend/src/modules/session-focus/components/SessionFocusMiniCard.vue`
- Create: `frontend/src/modules/session-focus/components/SessionFocusDrawer.vue`
- Create: `frontend/src/modules/session-focus/components/SessionFocusDock.vue`
- Create: `frontend/src/modules/session-focus/components/SessionCachePreferenceControl.vue`
- Modify: `frontend/src/components/navigation/AppHeader.vue`（用户菜单模板插入 1 个 `<SessionCachePreferenceControl />` 与 import）
- Modify: `frontend/src/layouts/PlatformLayout.vue`（挂载 `<SessionFocusDock v-if="authStore.isAuthenticated" />` 或在组件内自行判断登录态，登出自动停止）
- Modify: `frontend/src/i18n/zh.ts`、`frontend/src/i18n/en.ts`（`sessionFocus.*` 键中英完全对齐，`i18n/index.spec.ts` 已有键对齐测试可复用）
- Test: 上述组件/loader/dock 对应 `.spec.ts`
- E2E: `frontend/tests/e2e/session-focus-dock.spec.ts`（mock `/api/v1/session-monitors` 与 Nexum state/events 接口或 mock 路由模式按现有 Playwright 配置运行）

- [ ] **Step 1: 组件与 loader 测试 RED**

- `quick-session-adapter`：保留 `SessionChatPane` 原有自动标题测试；`SessionChatPane` 仍传 `session.id` 与 `session-title`（`AgentChatSurface` prop `sessionId`）且手动命名不覆盖。
- `chat-session-loader.spec.ts`：
  - 工作区：先 `getSessionBindingRequest` 再 `syncWorkspacePersonalSkillsRequest`，两者成功才创建 adapter 并返回 `chatSessionId = binding.sessionId`；Skill 同步 reject 时返回/抛出带可重试标记的错误且不创建 adapter；归档绑定返回 `readOnly: true`；源准备单飞去重（并发两次 `ensure` 只触发一次 `sendStoredSourcePreparation`）；
  - 快速会话：返回 `chatSessionId = quickSession.id`（平台 ID），adapter baseUrl 指向 `/api/v1/sessions/<id>/nexum`，调用 `syncPersonalSkills`，归档返回只读；
- `SessionFocusChatHost.spec.ts`（stub `SessionFocusChatView` 或注入 fake `<div class="fake-chat">` 观察 DOM 身份）：
  - 打开 2 个热槽后输入标记属性到热槽 A DOM，切到热槽 B 再切回，A 的 DOM 节点 `===` 原节点且标记仍在；
  - 第 3 个会话在温槽渲染，原 2 个热槽节点仍在 DOM；关闭抽屉（`drawerOpen=false`）热槽 DOM 依然 connected 且 `activeWarmKey` 为 `null`；
  - 切换温目标 W1/W2 时 KeepAlive 包装器复用（记录挂载次数，W2->W1 时 W1 `onMounted` 次数不再增加，`onActivated` 增加）；
  - pin W1 进热槽替换最旧热尾后，任意目标不会同时出现在热 `v-show` 活跃与温槽中。
- `SessionFocusDock.spec.ts` / `SessionFocusMiniCard.spec.ts`（内存路由 router）：
  - 小卡片最多渲染 store 传入的 10 条，包含标题、带文字的状态标签、进展文本，无「二进制」或百分比；无 item 时不渲染卡片；
  - 点行打开抽屉并 `router.push` 带 `focusSession=workspace:<uuid>`（保留已有 query 如 `tag`）；抽屉关闭 `focusSession` 移除；模拟浏览器 `router.back()` 抽屉关闭；
  - 非模态 `<aside role="dialog" aria-modal="false">`；关闭抽屉只切 `.is-open` class/visibility，抽屉 DOM 与热槽未销毁；ESC 在面板已收起时关闭抽屉；
  - 当前路由已是 `session-workbench` 且 `params.id === workspaceId` 时点击该项不设置活动抽屉目标（聚焦原页面聊天）；
  - CSS 断言/类名验证抽屉关闭态 `margin-right` 负宽、`.is-open` 态 `margin-left: 12px; margin-right: 0`（实际位置由 Playwright 在浏览器中测像素）。
- `PlatformLayout` / `AppHeader` 相关既有测试跑通（若 header 测试断言菜单项数量按快照/文本需同步更新最小预期）。

运行 `npx vitest run src/modules/session-focus src/modules/session/components/SessionChatPane.spec.ts src/layouts/PlatformLayout.spec.ts` 确认 RED。

- [ ] **Step 2: 实现 GREEN**

实现要点：
- 全部 `<AgentChatSurface>` 通过现有 `frontend/src/components/chat/AgentChatSurface.vue` 渲染，传 `:session-id="resolved.chatSessionId"`、`:adapter="resolved.adapter"`、`:title="resolved.title"`；不写任何聊天气泡、工具卡、审批卡或 textarea。
- `SessionFocusDock` 模板结构：

  ```vue
  <div v-if="isAuthenticated" class="focus-dock" :class="{ 'is-drawer-open': store.drawerOpen }">
    <SessionFocusMiniCard ... />
    <aside class="session-focus-drawer" :class="{ 'is-open': store.drawerOpen }" role="dialog" aria-modal="false" ...>
      <header class="session-focus-drawer__head">
        <!-- 标题、状态文字、固定热槽按钮（仅当前目标存在时）、工作台链接（仅 WORKSPACE）、关闭按钮 -->
      </header>
      <SessionFocusChatHost />
    </aside>
  </div>
  ```

  CSS 使用已验证的 `.focus-dock`（`--drawer-w: min(640px, 90vw)`）和抽屉关闭 `margin-left: 0; margin-right: calc(-1 * var(--drawer-w)); transform: translateX(16px); visibility: hidden;`、`.is-open` `margin-left: 12px; margin-right: 0; transform: translateX(0); visibility: visible;`、同步 `220ms ease` 过渡、`@media (prefers-reduced-motion: reduce)` 关闭过渡。窄屏（`window.innerWidth < 1040` 且 drawerOpen）给 dock 加 `.is-compact-card` 令小卡片列表隐藏（只留 38px 头）或宽 0 隐藏。
- `PlatformLayout.vue`：注入 `useAuthStore()`，仅在 `authStore.isAuthenticated` 时渲染 `<SessionFocusDock />` 并启动监控（`onMounted` + `watch(() => authStore.isAuthenticated, ...)` 启动/停止，离开登录/登出调 `monitorStore.stop()`）。`PlatformLayout` 是外层 `<RouterView>` 之上的布局，切换子路由不会卸载它。
- `AppHeader.vue`：只在 `user-menu` 内容区底部加分隔线 + `<SessionCachePreferenceControl />`（内部用 `ElInputNumber` + `change` 事件调 `setChatCacheLimit`，`@click.stop` 避免点击数字框关闭菜单），不展开其它逻辑。
- i18n：`zh.ts` 和 `en.ts` 所有 `sessionFocus.*` 键值对称（标题、待审批、待提问、运行中、失败、已完成、已取消、空闲、收起、展开、关闭、工作台、固定热缓存、移出热缓存、加载失败重试、缓存上限说明等）；中英文各自完整句子不拼语法。

- [ ] **Step 3: 单测、typecheck、build 全绿**

```bash
npm run test:unit
npm run typecheck
npm run build
```

- [ ] **Step 4: Playwright E2E 与双/三视口截图**

写 `frontend/tests/e2e/session-focus-dock.spec.ts`：
- 拦截 `GET /api/v1/session-monitors**` 返回 6 个 WORKSPACE + 6 个 QUICK 候选（接口本身只回 10 个 -> 构造恰好 10 个 item 返回）；拦截 workspace binding、session detail、personal-skills/sync 与 Nexum `/state`、`/messages`、`/events`（SSE 返回带 `run.started` 事件的 text/event-stream 后保持/结束）。
- 断言：小卡片出现且 `locator('.mini-session')` 数 ≤10；点第一行抽屉 `.is-open` 出现、小卡片右缘与抽屉左缘差为 `12±1px`、底边差 ≤1px；抽屉内存在 `nexum-chat` 自定义元素。
- 在 `<nexum-chat>` 内 textarea 填入草稿（nexum-ai 在 light DOM 渲染），点小卡片另一行再点回第一行：草稿仍在；关闭抽屉（用 close 按钮）再打开：草稿仍在。
- 断言关闭抽屉后小卡片 `right` 距视口右缘 `16±1px`。
- 打开抽屉同时 `page.route` 延迟 `/session-monitors` 1 秒触发手动刷新：断言原行 DOM element handle 未 detach。
- 文件树场景在现有编辑器页面或挂载 fixture 下截 1280/1440/1920 图存至测试报告目录（`.playwright-mcp` 或 `test-results` 不提交）。
- 运行：`npx playwright test tests/e2e/session-focus-dock.spec.ts`（按 `frontend/playwright.config.ts` 的 baseURL/webServer 配置执行）。

- [ ] **Step 5: 审计、提交、合并**

REST 文档门禁（T4 未新增/修改后端 Controller 路由，标记不适用，T1 已覆盖）；`code-review-spec` 与交互规范全项检查；`tasks.md` 仅 `4.1` 标 `[x]`；`commit --style=full` 提交（footer `Refs: OpenSpec parallel-session-focus task 4.1`）并合并回 `develop` 清理 worktree。

---

## 收尾（非 tracked task，对应 Workflow follow-up）

- 在 `develop` 上跑最终跨模块回归（后端监控与权限相关测试、前端全量 `npm run test:unit` + `npm run typecheck` + `npm run build`、E2E 重点用例）。
- 创建归档专用任务分支/worktree 执行 `openspec archive parallel-session-focus`（或 `openspec-sync-specs` 后归档，按本地 `openspec` CLI 支持），严格校验后提交归档结果并合并回 `develop`，清理 worktree，输出最终审计报告。
