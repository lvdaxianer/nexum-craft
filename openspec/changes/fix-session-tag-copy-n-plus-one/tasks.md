# Tasks

## Task 1: 批量复制 Fork 会话标签

- [x] 1.1 为 Repository 增加源会话到目标会话的单条批量复制操作，并补充持久化测试
- [x] 1.2 修改 `ConversationSessionService.copyTags()` 调用批量操作，补充 Fork 服务测试
- [x] 1.3 运行聚焦测试、后端全量测试、代码审查和最终审计

### Task boundary

- 模块：session tag persistence
- 负责内容：`ConversationSessionTagRepository`、`ConversationSessionService.copyTags()` 及其测试、相关 OpenSpec 资产
- 允许文件：`backend/src/main/java/com/nexumcraft/platform/session/repository/ConversationSessionTagRepository.java`、`backend/src/main/java/com/nexumcraft/platform/session/service/ConversationSessionService.java`、对应 `backend/src/test` 文件、`openspec/changes/fix-session-tag-copy-n-plus-one/`
- 不在范围：前端未提交改动、会话列表标签读取、Fork Runtime 复制、公开 API、数据库迁移
- 依赖：现有 `conversation_session_tags` 表结构与 Fork 事务边界
- 聚焦验证：`mvn -Dtest=ConversationSessionServiceTest test`；相关 Repository 持久化测试
- broader 验证：`mvn test`、`openspec validate fix-session-tag-copy-n-plus-one --strict`、`git diff --check`
- 交付证据：批量 SQL 查询次数固定、服务层不调用逐条 `add()`、测试与类型/构建检查通过
- 执行方式：主代理直接执行；本任务仅涉及两个后端文件和测试，委派会增加共享上下文与合并成本，记录此 fallback 不派发实现子代理
