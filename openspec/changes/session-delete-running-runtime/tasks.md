# Tasks

## 1. Runtime 取消网关

- [x] 1.1 在 `NexumSessionGateway` 及未配置 Runtime 的 fallback 中增加 `cancel(sessionId)` 契约；先在 `HttpNexumSessionGatewayTest` 增加 POST `/api/nexum/session/{id}/cancel`、404 幂等和非 2xx 稳定错误的失败测试，再实现 HTTP 网关并通过该测试。
- [x] 1.2 运行 Runtime 网关 focused test 与静态编译检查，确认 cancel 请求沿用服务令牌、URL 编码和 30 秒边界，且没有把 Runtime 响应体写入日志或 API 错误。

## 2. 会话清理编排

- [x] 2.1 在 `DefaultConversationSessionRuntimeProvisionerTest` 增加运行中会话删除的 RED 测试，断言调用顺序为 cancel → delete → 本地工作区清理，并断言 cancel 失败时不发送 delete 且保留可重试错误。
- [x] 2.2 修改 `DefaultConversationSessionRuntimeProvisioner.cleanup` 以串行执行 cancel、delete 和受控工作区清理；运行 provisioner focused test 与 `ConversationSessionServiceTest`，确认批量服务仍按会话逐项返回失败并保留失败记录。

## 3. 删除风险提示

- [x] 3.1 在 `SessionListPane.spec.ts` 先增加确认内容断言，证明单个与批量永久删除均告知“运行中的后台任务会被停止”，确认测试先失败。
- [x] 3.2 更新 `frontend/src/i18n/zh.ts` 与 `frontend/src/i18n/en.ts` 删除确认文案，运行 SessionListPane、SessionModePage 相关测试及前端类型检查。

## 4. 集成验证

- [ ] 4.1 运行后端会话模块测试、前端会话测试、OpenSpec validate 和项目构建命令，记录失败项并修复后重跑。
- [ ] 4.2 对照 proposal、spec、design 和本任务清单完成一致性审计，检查日志边界、外部调用幂等性、失败重试和前端重复触发保护，再提交任务分支。

## Workflow follow-up

- 合并任务分支到 `develop` 后验证集成分支祖先关系。
- 通过 OpenSpec verify 后归档该 change，并保留用户原有的 `SessionListPane.vue` 未提交修改。
