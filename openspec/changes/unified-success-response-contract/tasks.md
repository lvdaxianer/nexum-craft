# Tasks

## 1. Backend success envelope

- [x] 1.1 为 JSON 成功响应新增泛型 `ApiResponse<T>`，并先编写后端契约测试验证对象、列表、分页、创建响应的 `code/message/data` 顶层结构，以及 204/流响应不被包装；测试在 Controller 尚未改造前按预期失败
- [x] 1.2 修改所有对外 JSON Controller 的成功返回类型并使用统一包装，保留原 HTTP 状态码、错误响应、204、文件流、SSE 和透明代理流；运行后端聚焦 Controller 契约测试确认通过
- [x] 1.3 完成后端全量测试与 Controller 返回值扫描，确认不存在遗漏的裸 JSON 成功响应；记录 `mvn -q -f backend/pom.xml test` 结果为 197 tests、0 failures、0 errors、exit 0

## 2. Frontend transport and business APIs

- [x] 2.1 先为 HTTP transport、业务 API 和 Mock transport 编写 RED 测试，覆盖成功解包、空集合、`data: null`、204 和错误响应保持原错误字段；确认测试因未实现统一解包而失败。RED 证据：`npm run test:unit -- --run src/api/http-transport.spec.ts src/api/mock-response-contract.spec.ts`，新增解包断言 4 项按预期失败，既有错误映射与 204 断言通过
- [x] 2.2 修改 `HttpApiTransport`、Mock transport 及受影响业务 API 类型，使页面/store 获得 `data` 内的业务对象而不重复读取包装；运行前端聚焦测试确认通过。证据：API/业务模块聚焦测试 28 files、127 tests 通过；HTTP/Mock 契约测试 8/8 通过；`vue-tsc --noEmit` 通过
- [x] 2.3 运行前端完整单元测试、类型检查和生产构建，确认真实 HTTP 与 Mock 模式共享同一业务响应类型。证据：45 files、168 tests 通过；`vue-tsc --noEmit` 通过；`npm run build` 成功，2070 modules transformed

## 3. Contract documentation and final integration

- [x] 3.1 更新 `apis/` 业务模块文档的通用成功响应、列表/分页示例和迁移说明，覆盖受影响的外部 Controller/route，并验证文档与实现一致。新增 `apis/response-contract.md`，并在 8 个业务模块及前端 transport 文档中链接；`git diff --check` 通过
- [x] 3.2 执行 OpenSpec 严格校验、后端与前端全量验证、计划一致性审计和代码审查；修复发现的问题后再次验证并形成交付证据。证据：OpenSpec strict 通过；后端 `mvn -q -f backend/pom.xml test` exit 0，197 tests、0 failures、0 errors；Controller 扫描仅保留 204/文件流/透明代理例外；前端 45 files、168 tests、typecheck、build 全部通过

## Workflow follow-up

- 每个独立任务通过 RED/GREEN、领域审查、per-task audit 后单独提交，再合并回 `develop`。
- 所有任务完成并通过最终审计后归档 `unified-success-response-contract`。
