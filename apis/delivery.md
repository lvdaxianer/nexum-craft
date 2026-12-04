# Delivery POC API

交付 API 由 Spring Boot 提供，基础路径为 `/api/v1`。所有接口要求当前平台登录，平台范围从认证主体中解析，不接受客户端传入 `platformId`。

## 创建交付轮次

```http
POST /api/v1/workspaces/{workspaceId}/deliveries
Content-Type: application/json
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

当前交付错误码：`DELIVERY_NOT_FOUND`、`DELIVERY_INVALID_STATE`、`DELIVERY_VERSION_CONFLICT`、`DELIVERY_EXECUTION_FAILED`。

## Nexum Chat Protocol

Nexum Runtime 由独立 Bun 服务承载，使用 SQLite 文件保存 session、message 和 event。业务 round 保存 Nexum `sessionId` 与最后事件序号；本机 POC 前端使用受控的 Runtime token 访问 Chat Protocol，生产环境必须把这段访问替换为后端 bridge，不得把长期 token 编译进浏览器。SSE 重连使用 `afterSequence`，事件 sequence 单调递增。

前端首次创建 Nexum session 后必须绑定到交付轮次：

```http
POST /api/v1/deliveries/{roundId}/nexum-session
Content-Type: application/json

{ "sessionId": "nexum-session-id" }
```

一个 round 只能绑定一个 session；重复绑定同一 id 幂等，绑定不同 id 返回 `409 DELIVERY_INVALID_STATE`。
