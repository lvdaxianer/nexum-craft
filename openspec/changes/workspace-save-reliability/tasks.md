# Tasks

## 1. HTTP 请求可靠性

- [x] 1.1 以失败测试定义真实 HTTP transport 的默认超时中止、主动取消区分和网络错误中文映射；实现最小 transport 修复；验证 API 与重命名相关单元测试、typecheck 和 build 通过，并确认原有服务端业务错误解析不变

### Task boundary and dispatch plan

- 模块代理：前端 API transport 可靠性（主 agent 直接执行）
- 职责：仅修改 `frontend/src/api/http-transport.ts` 与对应
  `frontend/src/api/http-transport.spec.ts`，验证重命名调用方得到可恢复终态。
- 范围外：不修改后端 Controller/Service、数据库、SSE 适配器、现有页面布局和用户已有未提交文件。
- 依赖：现有 `ApiError`、`ApiClient` 的错误传播和全局 loading `finally` 生命周期。
- 聚焦验证：`npm run test:unit -- src/api/http-transport.spec.ts`。
- broader 验证：`npm run test:unit -- src/api frontend/src/modules/workspace frontend/src/modules/session/pages/SessionWorkbenchPage.spec.ts`、`npm run typecheck`、`npm run build`。
- 交接证据：RED 测试因缺少 timeout/network mapping 失败；GREEN 后 focused/broader/typecheck/build 均有新鲜退出码证据。
- 直接执行回退理由：任务只有一个共享 transport 文件和一个紧耦合测试文件，拆给实现 agent 会造成同文件重叠；当前可用 agent 不增加安全或并行收益，因此由主 agent 保持单一写入者。

### Per-task audit evidence

- 计划一致性：仅修改 HTTP transport、对应测试和变更说明，未触碰后端、SSE、布局或用户未提交文件。
- 代码审查：超时资源清理、调用方取消区分、错误映射、参数数量、方法长度、常量和中文注释已复核。
- 前端交互：现有重命名页面的 `catch/finally` 会接收标准化错误并复位局部 loading，既有失败重试测试保持通过。
- 验证结果：focused transport 10/10；broader 21 个测试文件、94 个测试；typecheck、build、OpenSpec strict validation 均通过。
- REST API 文档：N/A，本任务未新增或修改对外接口。

## Workflow follow-up

- 完成任务的计划一致性、代码规范、前端交互、可靠性和 per-task audit 后再勾选。
- 完成最终审计、OpenSpec 校验与归档后，再确认 `develop` 包含修复。
