# Proposal

## Why

Fork 会话复制标签时，当前实现对每个标签执行一次 INSERT；标签数量增长会线性增加数据库往返，形成写入型 N+1。需要把复制边界收敛为一次数据库批量操作，降低 Fork 延迟和连接占用。

## What Changes

- 为会话标签关联增加按源会话复制到目标会话的批量持久化操作。
- Fork 流程改为调用一次批量复制，不再在服务层逐标签写入。
- 补充服务层与持久化边界测试，验证空标签和多标签复制行为。

## Capabilities

### New Capabilities

无。本次只优化内部持久化实现，不改变外部可观察行为。

### Modified Capabilities

无。现有 `platform/session-query-boundaries` 已覆盖列表读取批量组装；本次不改变其行为契约。

## Impact

- 影响后端会话服务和会话标签 Repository。
- 不新增 API、数据库表、依赖或迁移。
- 现有 Fork 响应、权限校验和幂等行为保持不变。
