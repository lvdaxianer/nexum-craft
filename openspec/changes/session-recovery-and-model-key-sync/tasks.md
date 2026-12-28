# Tasks

## 1. 会话恢复与模型凭据同步

- [x] 1.1 为快速会话增加同一目标重复选择的 reload token、有限超时和可重试状态；为 Runtime prompt 增加当前模型配置同步并保持原 Session；先以 focused tests 证明重复点击不会重载、超时会显示重试、prompt 同步新模型，再实现并通过前端 `npm run test:unit -- --run src/modules/session/components/SessionChatPane.spec.ts src/modules/session/pages/SessionModePage.spec.ts` 与后端 `mvn -Dtest='*ConversationSession*Test,*DefaultConversationSessionRuntimeProvisionerTest,*HttpNexumSessionGatewayTest' test`

## Workflow follow-up

- 运行前端类型检查、生产构建、后端 session 模块测试和 OpenSpec 严格校验。
- 完成计划一致性审计、领域规则审查、per-task audit、提交并合并回 `develop`。
- 浏览器验收重复点击同一会话、刷新恢复和发送新消息。
- 完成最终审计并归档 OpenSpec change。
