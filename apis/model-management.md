# 模型管理 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 平台模型管理（`model-management`） |
| 文档路径 | `apis/model-management.md` |
| 模块职责 | 为平台管理员提供模型目录查询、创建、编辑、启停、设默认和删除能力 |
| 基础 URL / 版本 | `/api/v1` |
| 通用认证与约定 | Bearer Access Token；所有数据按 `nexum.platform-id` 隔离；JSON；错误响应包含 `errorCode`、`message`、`traceId` |

### 1.1 Controller / route 覆盖表

| Controller / 路由归属 | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `ModelController` | `GET /api/v1/models` | [查询模型](#21-查询模型) | 已覆盖 |
| `ModelController` | `POST /api/v1/models` | [创建模型](#22-创建模型) | 已覆盖 |
| `ModelController` | `PUT /api/v1/models/{modelId}` | [编辑模型](#23-编辑模型) | 已覆盖 |
| `ModelController` | `DELETE /api/v1/models/{modelId}` | [删除模型](#24-删除模型) | 已覆盖 |
| `ModelController` | `POST /api/v1/models/{modelId}/default` | [设置默认模型](#25-设置默认模型) | 已覆盖 |
| `ModelController` | `POST /api/v1/models/{modelId}/enabled` | [切换模型状态](#26-切换模型状态) | 已覆盖 |

通用请求头：`Authorization: Bearer <ACCESS_TOKEN>`、`Accept: application/json`；写请求另需 `Content-Type: application/json`。请求 Cookie：不适用。所有写请求要求 `platform:user:manage` 权限。响应 Cookie：不适用。

## 2. 端点

### 2.1 查询模型

`GET /api/v1/models`

查询参数：`keyword` 可选字符串，最长 128；`type` 可选枚举 `text-generation|multimodal`；`enabled` 可选布尔值；`page` 默认 1，最小 1；`pageSize` 默认 20，范围 1-100。

服务来源 `provider` 使用平台枚举：`company-gateway`（公司统一模型网关）、`private-inference-node`（私有化推理节点）、`local-model-service`（本地模型服务）、`openai-compatible-gateway`（OpenAI 兼容协议网关）。能力标签 `capabilities` 使用平台枚举：`text-input`、`code-generation`、`code-completion`、`code-analysis`、`reasoning`、`long-context`、`image-input`、`image-understanding`、`tool-calling`、`function-calling`、`streaming`。前端必须通过下拉选项提交，后端拒绝未知枚举值。

成功返回 `200`：

```json
{"items":[{"id":1,"name":"Nexum Code Pro","provider":"company-gateway","model":"nexum-code-pro","type":"text-generation","contextWindow":131072,"capabilities":["code-generation","reasoning"],"description":"面向线上 Coding 的公司统一模型。","enabled":true,"isDefault":true}],"page":1,"pageSize":20,"total":1,"totalPages":1}
```

### 2.2 创建模型

`POST /api/v1/models`

请求体字段：`name`、`provider`、`model` 为必填字段，其中 `provider` 必须为服务来源枚举；`type` 必须为 `text-generation` 或 `multimodal`；`contextWindow` 为 1 以上整数；`capabilities` 为最多 20 个能力枚举值；`description` 最长 500 字符；`enabled` 默认 true；`isDefault` 默认 false。未知枚举值返回 `400 VALIDATION_ERROR`。未知字段拒绝或忽略，不能写入 Key 等受保护字段。

成功返回 `201`，响应体为单个模型摘要。重复 `model` 返回 `409 CONFLICT`。

### 2.3 编辑模型

`PUT /api/v1/models/{modelId}`

路径参数 `modelId` 为正整数。请求体字段与创建相同。当前默认模型不能被改为非默认或改成其他类型；不存在返回 `404`，标识冲突返回 `409`。

### 2.4 删除模型

`DELETE /api/v1/models/{modelId}`

成功返回 `204`。默认模型返回 `409`，不存在返回 `404`。前端必须先完成确认交互。

### 2.5 设置默认模型

`POST /api/v1/models/{modelId}/default`

无请求体。目标模型必须已启用；服务在事务中取消同类型旧默认并设置目标模型。成功返回 `200` 和模型摘要。

### 2.6 切换模型状态

`POST /api/v1/models/{modelId}/enabled`

请求体：`{"enabled":true}`。默认模型不能设置为 false；成功返回 `200` 和模型摘要。

## 3. 错误响应

所有错误返回 `application/json`：

```json
{"errorCode":"CONFLICT","message":"请求冲突","traceId":"trace_example_001","details":{}}
```

常见状态：`400 VALIDATION_ERROR`、`401 UNAUTHORIZED`、`403 FORBIDDEN`、`404 NOT_FOUND`、`409 CONFLICT`、`500 INTERNAL_ERROR`。调用方应按 `errorCode` 分支，并使用 `traceId` 排障；不得把服务端堆栈展示给用户。

## 4. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/models' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"name":"Vision Explore","provider":"company-gateway","model":"vision-explore","type":"multimodal","contextWindow":65536,"capabilities":["text-input","image-input"],"description":"多模态探索模型","enabled":true,"isDefault":false}'
```

```http
HTTP/1.1 201 Created
Content-Type: application/json

{"id":2,"name":"Vision Explore","provider":"company-gateway","model":"vision-explore","type":"multimodal","contextWindow":65536,"capabilities":["text-input","image-input"],"description":"多模态探索模型","enabled":true,"isDefault":false}
```
