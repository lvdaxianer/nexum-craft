# Tasks

## 1. 批量会话后端契约与实现

- [x] 1.1 先为批量归档、批量删除的请求校验、平台/操作者范围隔离、状态约束、部分成功结果和 Runtime/工作区清理失败恢复编写后端契约测试，再实现 DTO、仓储批量查询/更新、服务和 Controller；验证目标测试覆盖空集合、超过上限、混合越权 ID、活动会话拒绝删除、归档成功和删除部分失败。
- [x] 1.2 更新 `apis/session-management.md`，补充两个批量端点的完整请求、响应、错误和 curl 示例；验证 Controller 覆盖表和模块文档自检通过。

## 2. 会话列表批量交互

- [x] 2.1 先为活动页批量归档、归档页批量删除、当前页全选、确认弹窗、pending 禁止重复触发、部分成功保留失败项和当前会话 URL 清理编写前端测试，再实现 API、Store、页面和列表组件；验证会话模块测试通过且不再使用逐条批量请求。
- [x] 2.2 为批量操作补齐中文文案、危险操作样式、无数据/筛选/分页边界和可访问性状态；验证前端类型检查和生产构建通过。

## 3. 集成验证与审计

- [x] 3.1 运行后端会话相关测试、前端会话相关测试、全量前端单测、前端类型检查、前端构建和 OpenSpec 严格校验；核对实现与 proposal/spec/design/tasks 逐项一致并记录审计结果。

## Workflow follow-up

- 完成代码审查、逐任务审计并提交符合项目规范的任务提交。
- 合并回 `develop`，确认祖先关系和工作树清洁后归档 OpenSpec change。

## Verification audit

- 后端会话 focused tests：通过；后端全量 759 个测试中 758 个通过，唯一失败为既有的 `GlobalSkillSourceProvisionerTest.rejectsZipSlipWithoutWritingOutsideGlobalRoot`，与本次会话批量改动无关。
- 前端全量单测：145 个测试文件、754 个测试通过；类型检查和生产构建通过。
- OpenSpec：`openspec validate session-batch-operations --strict` 通过。
- 可靠性边界：批量归档使用范围锁定查询；批量删除最多 50 个、按项返回失败、Runtime 清理不持有数据库事务，成功元数据使用一次短事务批量删除；前端使用单次批量请求并保留失败项。
