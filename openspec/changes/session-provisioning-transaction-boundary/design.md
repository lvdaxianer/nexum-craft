# Design

## 事务边界

`ConversationSessionService.create` 不再由一个覆盖整个流程的 `@Transactional` 包裹。工作区占位记录通过短事务 `saveAndFlush` 提交；之后在事务外执行文件系统准备、模型读取和 Nexum Runtime 创建；最后仅用短事务保存 `ConversationSession` 元数据。

Runtime 初始化期间不持有会话表的数据库写锁或连接。任一步失败都调用现有补偿清理逻辑，避免遗留工作区。

## 请求截止时间

普通 API 继续使用现有短请求策略；创建快速会话单独使用 60 秒初始化截止时间，覆盖 Runtime 初始化的正常耗时，但不把 SSE 长连接重新放回固定超时模型。

## Skill 同步交互

会话路由切换只加载会话元数据和已有聊天运行时，不调用个人 Skill 同步接口。会话响应携带该会话最近一次 Skill 快照版本，当前用户摘要携带当前 Skill 集合版本；两个版本不一致时页面显示非阻塞提示和“立即同步”按钮。同步仅由用户点击触发，失败不禁用聊天输入。

## 验证

- 服务层测试证明创建方法不持有覆盖 Runtime 的事务，且工作区写入发生在 Runtime 初始化之前。
- 服务层测试证明 Runtime 失败仍执行清理。
- 前端 HTTP transport 测试证明创建请求使用独立 deadline。
- 运行全量后端测试、前端测试、类型检查、构建和严格 OpenSpec 校验。
