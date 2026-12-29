# Design

## Context

Fork 已在服务层校验源会话属于当前操作者，并在同一短事务中创建目标会话。标签复制当前先读取源标签 ID，再对每个 ID 调用单条 INSERT，导致写入次数与标签数量成正比。

## Goals / Non-Goals

**Goals:**

- 让标签复制使用一次数据库 `INSERT ... SELECT` 完成。
- 保留源会话授权边界、目标会话标识和标签关系的现有语义。
- 用测试证明服务层不再逐条调用 `add()`，并验证实际 SQL 可执行。

**Non-Goals:**

- 不修改列表卡片的标签批量读取逻辑。
- 不新增批量标签管理 API。
- 不调整 Fork 的 Runtime 复制、事务或幂等流程。

## Decisions

- 采用 `INSERT INTO ... SELECT tag_id FROM conversation_session_tags WHERE session_id = :sourceId`，在数据库内直接复制关系。
- 不采用服务层循环、并行 Promise 或逐条 JDBC batch；这些仍保留按标签执行的调用边界，不能消除本次 N+1 根因。
- 保持 `conversation_session_tags` 现有主键约束；Fork 目标会话是新建会话，不需要额外去重逻辑。

## Risks / Trade-offs

- [数据库方言] `INSERT ... SELECT` 与现有 PostgreSQL/H2/SQLite 方言兼容性需要集成测试验证 → 使用项目已有测试数据库执行持久化测试。
- [事务边界] 批量复制失败应继续让 Fork 事务失败并走既有补偿路径 → 不改变 `fork()` 的事务和异常处理结构。
