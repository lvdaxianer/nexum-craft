# 项目管理 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 项目管理（`project-management`） |
| 基础 URL / 版本 | `/api/v1` |
| 模块职责 | 创建、查询、编辑和删除平台项目，并持久化一组文本生成模型和一组多模态模型 |
| 认证与隔离 | Bearer Access Token；所有项目和模型绑定按 `nexum.platform-id` 隔离 |

### 1.1 Controller / route 覆盖表

| Controller | 对外端点 | 覆盖状态 |
| --- | --- | --- |
| `ProjectController` | `GET /api/v1/projects` | 已覆盖 |
| `ProjectController` | `GET /api/v1/projects/{id}` | 已覆盖 |
| `ProjectController` | `POST /api/v1/projects` | 已覆盖 |
| `ProjectController` | `PUT /api/v1/projects/{id}` | 已覆盖 |
| `ProjectController` | `DELETE /api/v1/projects/{id}` | 已覆盖 |

除删除项目的 `204 No Content` 外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；本文成功响应示例展示 `data` 内层。

## 2. 双模型契约

创建和更新请求必须同时提供 `textModelId` 与 `multimodalModelId`。服务端逐个校验模型属于当前平台、处于启用状态且类型匹配；不会从平台默认值推导，也不会写入缺少模型绑定的项目。

请求字段：

```json
{
  "name": "订单服务重构",
  "description": "支付订单服务改造",
  "type": "git",
  "source": "https://git.example.com/group/orders.git",
  "textModelId": 12,
  "multimodalModelId": 15
}
```

`type` 只能是 `git`、`folder`、`blank`；`name` 最长 128 字符；`description` 最长 500 字符；`source` 最长 512 字符。缺少任一模型 ID 返回 `400 VALIDATION_ERROR`；模型不存在或不属于当前平台返回 `404 NOT_FOUND`；模型停用或类型不匹配返回 `400 PROJECT_MODEL_INVALID`。
同一平台的项目名称不区分大小写且必须唯一；重复创建或改名冲突返回 `409 CONFLICT`。

## 3. 端点

### 3.1 查询项目列表

`GET /api/v1/projects`

成功返回 `200` 和当前平台项目数组。列表与详情都返回两个模型的持久化 ID 及可展示摘要。

### 3.2 查询项目详情

`GET /api/v1/projects/{id}`

不存在或不属于当前平台返回 `404 NOT_FOUND`。

项目管理页的项目抽屉和项目详情页在打开/进入对应项目后，才调用此详情接口；项目列表页不会为了尚未打开的项目抽屉预取详情。

### 3.3 创建项目

`POST /api/v1/projects`

成功返回 `201`。项目写入和双模型校验在同一事务内执行。

### 3.4 编辑项目

`PUT /api/v1/projects/{id}`

请求体与创建相同。模型校验失败时保留原项目，不留下半成品绑定。

### 3.5 删除项目

`DELETE /api/v1/projects/{id}`

成功返回 `204`。不存在或不属于当前平台返回 `404 NOT_FOUND`。

## 4. 成功响应

```json
{
  "id": 31,
  "name": "订单服务重构",
  "description": "支付订单服务改造",
  "type": "git",
  "source": "https://git.example.com/group/orders.git",
  "workspaceCount": 0,
  "memberCount": 1,
  "updatedAt": "2026-12-05T08:00:00Z",
  "textModel": {
    "id": 12,
    "name": "Nexum Code Pro",
    "model": "nexum-code-pro",
    "type": "text-generation",
    "enabled": true
  },
  "multimodalModel": {
    "id": 15,
    "name": "Vision Explore",
    "model": "vision-explore",
    "type": "multimodal",
    "enabled": true
  }
}
```

## 5. 错误响应

```json
{
  "errorCode": "PROJECT_MODEL_INVALID",
  "message": "项目模型绑定无效",
  "traceId": "trace_example_001",
  "details": {}
}
```

通用错误：`400 VALIDATION_ERROR`、`400 PROJECT_MODEL_INVALID`、`401 UNAUTHORIZED`、`404 NOT_FOUND`、`409 CONFLICT`、`500 INTERNAL_ERROR`。错误响应不返回其它平台的模型名称、ID 或状态。

## 6. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/projects' +  --header 'Authorization: Bearer <ACCESS_TOKEN>' +  --header 'Content-Type: application/json' +  --header 'Accept: application/json' +  --data '{"name":"订单服务重构","description":"支付订单服务改造","type":"git","source":"https://git.example.com/group/orders.git","textModelId":12,"multimodalModelId":15}'
```
