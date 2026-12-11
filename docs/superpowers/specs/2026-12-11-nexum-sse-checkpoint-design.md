# Nexum SSE 事件序号并发修复设计

## 目标

消除工作区会话 SSE 事件流在重连或并发消费时因 `SessionBinding` 乐观锁冲突而断流的问题，避免前端显示“Nexum 事件流连接失败”，同时保证事件序号只增不减。

## 现状与根因

`SessionNexumBridgeService` 在转发事件流时逐条解析 `data:` 内容，并调用 `SessionBindingService.recordEventSequence`。当前实现先查询 `SessionBinding`，再修改 `lastEventSequence` 并调用 JPA `save`。多个事件流请求或自动重连请求同时更新同一个带 `@Version` 的绑定记录时，后提交的事务抛出 `ObjectOptimisticLockingFailureException`。

事件流响应已经设置为 `text/event-stream` 并提交给浏览器，异常继续进入普通 JSON 全局异常处理器后又触发 `HttpMessageNotWritableException`，因此原始并发错误被包装成连接失败提示。

## 方案对比

### 方案 A：原子单调 checkpoint 更新（采用）

新增按平台、工作区和序号条件更新的 Repository 操作，在数据库中以 `last_event_sequence = max(last_event_sequence, incoming)` 的语义完成更新，并同步递增实体版本。事件流只把 checkpoint 当作可恢复状态，不再对单条事件依赖实体读改写。

优点是并发安全、不会因重连造成实体乐观锁冲突，数据库仍保留最高已转发序号。缺点是需要维护一条显式的条件更新语句和对应持久化测试。

### 方案 B：保留 JPA 读改写并对乐观锁重试

捕获 `ObjectOptimisticLockingFailureException`，重新读取实体并重试有限次数。

优点是改动较小；缺点是高频 SSE 事件仍会争用同一行，重试会放大数据库压力，无法从根上消除热点。

### 方案 C：只在 SSE 结束时写入 checkpoint

在单次事件流结束时写入该连接观察到的最高序号。

优点是数据库写入次数少；缺点是长连接异常断开时可能丢失 checkpoint，重连会重复回放更多事件，不适合作为唯一恢复策略。

## 详细设计

1. `SessionBindingRepository` 增加原子更新方法，限定 `platformId`、`workspaceId` 和 `status=ACTIVE`，只有传入序号更大时才更新 `lastEventSequence`，并递增 `version`。
2. `SessionBindingService.recordEventSequence` 保留工作区访问校验，改为调用原子更新，不再执行实体查询和 `save`。重复序号或低序号视为幂等 no-op。
3. `SessionNexumBridgeService.collectSequence` 将 checkpoint 写入视为可恢复的旁路操作：单次数据库冲突或暂时性持久化异常记录带 trace 上下文的安全告警并继续转发当前 SSE；JSON 解析错误继续只跳过当前非标准事件。
4. `SessionNexumBridgeService.proxy` 对响应已经提交后的客户端断开不再尝试返回普通 JSON 错误；响应尚未提交时仍沿用现有 `DELIVERY_NEXUM_UNAVAILABLE`/项目错误契约。
5. 不修改 `nexum-ai` 版本或前端协议；客户端自动重连仍从服务端返回的事件序号继续订阅。

## 测试与验收

- Repository/Service 测试验证重复、乱序和并发序号更新后只保留最大值，不产生乐观锁异常。
- Bridge 测试模拟 checkpoint 持久化冲突，验证 SSE 事件仍被完整转发且不会再次进入 JSON 异常处理。
- 运行后端聚焦测试、后端全量测试、前端相关单测和前端构建。
- 运行时观察同一工作区 `/events` 重连，确认不再出现 `ObjectOptimisticLockingFailureException` 和 `No converter ... text/event-stream`。
