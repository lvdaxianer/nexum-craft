# Design: 用户级 Skill 版本与非阻塞会话同步

## Context

个人 Skill 集合由个人上传资源和用户加入的公共资源组成。会话同步目前使用 fingerprint 判断变化，但同步服务在一个 `@Transactional` 方法内取得会话写锁后调用文件物化和 Runtime HTTP；在 SQLite 单连接池部署中，这会阻塞所有后续会话查询。

## Decisions

### 1. 用单独的用户版本表作为同步判定事实

新增 `personal_skill_versions`，唯一键为 `(platform_id, user_id)`，保存 `version`。首次创建从 `1` 开始，成功的个人集合变更使用原子递增。版本服务由个人库和个人上传服务调用；公共 Skill 当前版本切换时，递增绑定该公共 Skill 的所有用户版本，使用户版本仍然覆盖其实际个人库内容变化。

版本递增发生在同一数据库事务中，只有业务变更最终提交时才对外可见。没有个人 Skill 变更的重复加入、无效移除和被跳过的公共同名上传不递增版本。

### 2. 会话同时保存已同步的用户版本

`conversation_sessions` 和 `nexum_session_bindings` 新增 `personal_skill_version`，空值表示从未成功同步。同步入口短读事务读取当前用户版本、会话版本、资源列表、Runtime Session ID、旧名称快照和受控工作区路径，并在版本相等时立即返回 `changed=false`。

资源列表在读事务内 materialize 为不可变同步快照，事务结束后不得再通过懒加载访问数据库。fingerprint 继续在同步快照上计算并写入，保证历史兼容和诊断可见性，但不再承担是否调用 Runtime 的首要判断。

### 3. 外部同步不持有数据库锁

真正需要 Runtime 的路径分成三个阶段：

1. 短读事务：校验归属/归档状态，读取版本和资源快照。
2. 事务外：按快照物化目录、调用 Runtime 替换个人来源、清理旧目录；Runtime HTTP 受连接/响应/总时限约束。
3. 短写事务：锁定会话或绑定，重新读取用户版本。只有当前版本仍等于快照版本时，才写入 fingerprint、名称和 `personal_skill_version`；若版本已变化，保留旧确认状态并返回稳定可重试冲突，下一次请求同步最新集合。

单进程内按平台、用户和会话/绑定键串行化同步，避免同一进程内两个 Runtime 对账交叉覆盖；最终写入的版本校验仍是数据正确性的最后防线。数据库锁只覆盖短读/短写，不覆盖 Runtime 或文件系统调用。

### 4. 前端只把同步作为当前聊天能力的前置状态

前端继续为每个会话维护 pending/success/error；版本相同时后端快速返回，页面直接挂载聊天。列表加载和同步请求保持独立，列表失败只显示列表错误并保留当前上下文；同步失败显示重试入口，不清除会话选择，也不无限自动重试。

## Compatibility and Migration

1. 添加版本表和两个会话版本列；既有会话版本为空，首次进入按当前用户版本执行一次同步。
2. 保留现有 fingerprint/name 列和 response fingerprint 字段，客户端可以继续读取 fingerprint。
3. 同步响应增加 `skillVersion`，旧客户端忽略该字段仍可工作。

## Test Strategy

- 领域单测验证用户版本从 1 开始、成功增删改递增、无实际变化不递增。
- 同步服务单测验证同版本不调用 Runtime、不同版本调用一次、Runtime 失败不写版本、并发变化不确认旧版本，以及外部调用不在事务锁范围内。
- 迁移/实体测试验证版本列和唯一约束。
- 前端单测验证同步响应版本解析、pending/error/retry，以及列表请求与同步请求独立。
- 执行 Maven 全量测试、前端 unit/typecheck/build、OpenSpec strict validation 和 API 文档覆盖检查。
