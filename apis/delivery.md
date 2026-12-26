# Delivery POC API

交付 API 由 Spring Boot 提供，基础路径为 `/api/v1`。所有接口要求当前平台登录和 `menu:projects`，平台范围从认证主体中解析，不接受客户端传入 `platformId`；即使直接调用接口，缺少该菜单权限也返回 `403 FORBIDDEN`。

JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；本文示例中的 `DeliveryResponse` 等字段均位于 `data` 内层。错误响应保持 `errorCode/message/traceId/details` 根结构。

## 创建交付轮次

```http
POST /api/v1/workspaces/{workspaceId}/deliveries
Content-Type: application/json
Idempotency-Key: delivery-create-001
Authorization: Bearer <access-token>

{
  "title": "需求文档",
  "content": "需要从需求文档完成部署验收"
}
```

同一平台工作区只有一份 source material。正文或标题与已保存材料不同会返回 `409 DELIVERY_INVALID_STATE`，不会覆盖历史事实。

响应为 `DeliveryResponse`，包括 `material`、`round`、`artifacts` 和 `executions`。创建时自动生成 `requirement` v1 且状态为 `APPROVED`。

## 查询交付快照

```http
GET /api/v1/deliveries/{roundId}
```

后端只返回当前平台和当前用户可访问范围内的 round。未知或跨平台 round 返回 `404 DELIVERY_NOT_FOUND`。

## 生成阶段制品

```http
POST /api/v1/deliveries/{roundId}/artifacts
Content-Type: application/json
Idempotency-Key: artifact-prd-001

{
  "stage": "prd",
  "content": "# PRD\n..."
}
```

`stage` 顺序固定为：`requirement`、`prd`、`openspec`、`development`、`testing`、`deployment`。除 requirement 外，只有前一阶段存在已审核通过制品时才能生成；生成结果为 `PENDING_REVIEW`。

被拒绝制品可以重新生成，版本号递增并通过 `previousArtifactId` 关联。`PENDING_REVIEW` 或 `APPROVED` 制品不能被覆盖。

## 审核制品

```http
POST /api/v1/deliveries/{roundId}/artifacts/prd/review
Content-Type: application/json
Idempotency-Key: review-prd-001

{
  "version": 1,
  "approved": true,
  "comment": "通过"
}
```

审核是人工门。已审核或未知版本返回 `409 DELIVERY_INVALID_STATE` / `404 DELIVERY_NOT_FOUND`。

## 执行测试与部署

```http
POST /api/v1/deliveries/{roundId}/testing/run
POST /api/v1/deliveries/{roundId}/deployment/run
```

POC 只允许仓库固定命令：后端 `mvn test`、`mvn package -DskipTests`，前端 `npm run test:unit`、`npm run build`。客户端不能提交命令字符串。

测试执行完成后保存 exit code、摘要和截断日志。部署会把后端 jar、前端 dist 和 manifest 复制到 `.delivery-runs/{roundId}`；只有文件健康检查成功时 deployment execution 才会是 `SUCCEEDED`。

## 错误响应

错误统一使用现有 `ApiErrorResponse`：

```json
{
  "errorCode": "DELIVERY_INVALID_STATE",
  "message": "交付状态不允许当前操作",
  "traceId": "...",
  "details": {}
}
```

当前交付错误码：`DELIVERY_NOT_FOUND`、`DELIVERY_INVALID_STATE`、`DELIVERY_VERSION_CONFLICT`、`DELIVERY_EXECUTION_FAILED`、`DELIVERY_NEXUM_UNAVAILABLE`、`IDEMPOTENCY_CONFLICT`。

POC 的测试和部署执行采用服务端状态去重：同一轮次已有成功执行时重复调用只返回既有快照，不重复执行命令。创建 round、生成制品和审核制品使用持久化 `Idempotency-Key`；相同键与相同请求只返回原资源，键对应不同请求返回 `409 IDEMPOTENCY_CONFLICT`。制品版本由服务端生成，客户端不能提交版本号覆盖既有制品。

`round.version` 是快照版本字段；客户端提交审核时必须带制品 `version`，服务端发现制品已经审核或版本不存在时返回冲突/不存在错误。

## Nexum Chat Protocol

Nexum Runtime 由独立 Bun 服务承载，使用平台配置的 PostgreSQL 保存 session、message、execution、幂等记录和 event。业务 round 保存 Nexum `sessionId` 与最后事件序号。前端只访问 Spring 的 round-scoped bridge，不持有 Runtime token；Spring 校验当前登录用户、round、session id 和允许的 Chat Protocol 路径后，才把请求转发到 Nexum。SSE 重连使用 `afterSequence`，bridge 会记录已转发的最大 sequence，事件 sequence 单调递增。

前端首次创建 Nexum session 后必须绑定到交付轮次。稳定的 Runtime 创建路径是 `/api/nexum/session`，模型同步和 Runtime 管理路径不经过浏览器：

```http
POST /api/v1/deliveries/{roundId}/nexum/api/nexum/session
Content-Type: application/json
Authorization: Bearer <access-token>

{ "directory": "client-value-is-replaced-by-bridge", "name": "需求交付会话", "mode": "build" }
```

bridge 会把 `directory` 替换为服务端计算的工作区目录，然后在 Spring 侧把返回的 session id 绑定到 round。一个 round 只能绑定一个 session；重复绑定同一 id 幂等，绑定不同 id 返回 `409 DELIVERY_INVALID_STATE`。前端 ChatSurface 的历史、消息、权限、问题、取消、继续和 SSE 请求都使用同一 round-scoped bridge base URL；前端会先基于当前浏览器 origin 将 bridge 路径解析为绝对 HTTP(S) URL，避免 Nexum SSE 初始化出现 `Invalid URL`。完整的 Spring/Runtime 协议见 [`docs/nexum-runtime-springboot-protocol.md`](../docs/nexum-runtime-springboot-protocol.md)。

## Runtime 启动自检

`nexum-runtime/package.json` 声明 Bun `>=1.4.4`，当前依赖 `nexum-ai@1.3.0`。启动前必须提供 Runtime token、端口和 `NEXUM_DATABASE_URL`；模型 id、模型 base URL、模型名可以由 Spring 在创建项目会话前同步。`NEXUM_PORT` 必须是 `0..65535` 的整数，PostgreSQL 连接检查和 Nexum schema migration 必须完成后才报告 ready。任一配置或数据库检查失败时 Runtime 在监听业务端口前退出。
