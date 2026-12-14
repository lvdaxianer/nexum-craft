# Tasks

## 1. 共享克隆流与来源分流

- [x] 1.1 提取共享工作区克隆流并完成后端 Git 来源分流；有效 Git 来源保留分支校验，Git 地址为空时复制完整工作区且不应用 Git 分支；验证对应 Vitest 与 WorkspaceController 聚焦测试先 RED 后 GREEN。

## 2. 项目抽屉与会话右键入口

- [ ] 2.1 在项目抽屉活动工作区行复用克隆弹窗和共享流程，增加“克隆会话”入口并覆盖加载、成功导航、失败恢复；验证 ProjectDrawer 聚焦测试。
- [ ] 2.2 在工作区标签上实现仅作用于标签的自定义右键菜单，支持“克隆会话”、点击外部、Escape、边缘定位和键盘可达；验证 WorkspaceTabStrip/SessionWorkbenchPage 聚焦测试。

## 3. 会话 AI 准备与集成验证

- [ ] 3.1 将克隆成功后的来源上下文接入新会话创建完成时机，确保有效 Git 来源只发送一次目标分支准备消息，无 Git 来源不发送 Git 指令；验证 source-preparation 和会话初始化测试。
- [ ] 3.2 运行前端聚焦测试、前端构建、后端工作区测试和 OpenSpec 严格校验，完成计划一致性与交互可靠性审计并记录证据。

## Workflow follow-up

- 完成所有任务后执行 `openspec verify`，通过代码审查、逐任务审计和提交门禁。
- 将完成的 change 归档，并确认归档结果已合并回 `develop`。

## Task boundary and execution plan

- Module agent: `workspace-clone-flow`（主代理直接执行，原因是前端共享流程与后端克隆分流共享同一份 Git 来源契约，拆分实现会增加接口漂移风险）。
- Owned responsibility: `frontend/src/modules/workspace` 的共享克隆状态与来源判断；`frontend/src/modules/session/source-preparation.ts` 的来源消息边界；`backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceManagementService.java` 的无来源复制策略；对应聚焦测试。
- Out of scope: 项目 Git 地址编辑页面、创建全新 Git 分支、模型工具权限模型、项目抽屉和会话标签入口（任务 2）、右键菜单视觉与路由集成（任务 2）。
- Dependencies: 现有 `POST /workspaces/{id}/clone`、`GET /workspaces/{id}/branches`、项目来源字段和一次性 sessionStorage 机制。
- Focused verification: `frontend/npm run test -- src/modules/session/source-preparation.spec.ts src/modules/workspace/components/WorkspaceCloneDialog.spec.ts`；`./mvnw -q -Dtest=WorkspaceControllerTest test`。
- Broader verification: `frontend/npm run build`；`./mvnw -q test`。
- Handoff evidence: 测试先以预期行为 RED，再以最小实现 GREEN；提交 diff、测试输出、OpenSpec 任务状态和无敏感文件检查结果。
