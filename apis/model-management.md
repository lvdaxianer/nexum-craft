# 模型管理 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 平台模型管理（`model-management`） |
| 文档路径 | `apis/model-management.md` |
| 模块职责 | 为平台管理员提供模型目录查询、创建、编辑、探测、启停、设默认和删除能力 |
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
| `ModelController` | `POST /api/v1/models/{modelId}/probe` | [探测模型连接](#27-探测模型连接) | 已覆盖 |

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

请求体字段：`name`、`provider`、`model`、`contextWindow`、`accessUrl` 为必填字段，其中 `provider` 必须为服务来源枚举；`type` 必须为 `text-generation` 或 `multimodal`；`contextWindow` 为 1 以上整数，前端不提供默认值，必须由调用方手动填写；`accessUrl` 为服务访问 URL；`apiKey` 可选且仅写入服务端密文，不会回显；`capabilities` 为最多 20 个能力枚举值；`description` 最长 500 字符；`enabled` 默认 true；`isDefault` 默认 false。服务端会先访问 `accessUrl` 下的目标模型进行连接、认证和能力探测，探测成功后才在短事务内落库。未知枚举值返回 `400 VALIDATION_ERROR`；探测失败返回 `400 MODEL_PROBE_FAILED` 且不保存模型。

成功返回 `201`，响应体为单个模型摘要，包含最近一次探测状态、耗时和探测到的能力。重复 `model` 返回 `409 CONFLICT`。

### 2.3 编辑模型

`PUT /api/v1/models/{modelId}`

路径参数 `modelId` 为正整数。请求体字段与创建相同；编辑时 `apiKey` 留空表示沿用已配置凭据。服务端同样会先探测新配置，成功后才更新。当前默认模型不能被改为非默认或改成其他类型；不存在返回 `404`，标识冲突返回 `409`，探测失败返回 `400 MODEL_PROBE_FAILED` 且保留原配置。

### 2.4 删除模型

`DELETE /api/v1/models/{modelId}`

成功返回 `204`。默认模型返回 `409`，不存在返回 `404`。前端必须先完成确认交互。

### 2.5 设置默认模型

`POST /api/v1/models/{modelId}/default`

无请求体。目标模型必须已启用；服务在事务中取消同类型旧默认并设置目标模型。成功返回 `200` 和模型摘要。

### 2.6 切换模型状态

`POST /api/v1/models/{modelId}/enabled`

请求体：`{"enabled":true}`。默认模型不能设置为 false；成功返回 `200` 和模型摘要。

### 2.7 探测模型连接

`POST /api/v1/models/{modelId}/probe`

无请求体。服务端使用已保存的访问 URL 和密文 API Key 请求目标模型，并返回 `200` 和更新后的模型摘要。响应中的 `probeStatus`、`probeLatencyMs`、`probeAt`、`probeMessage` 和 `probedCapabilities` 表示本次探测结果；探测失败也会记录失败状态和耗时，但不会修改模型的业务配置。

## 3. 错误响应

所有错误返回 `application/json`：

```json
{"errorCode":"CONFLICT","message":"请求冲突","traceId":"trace_example_001","details":{}}
```

常见状态：`400 VALIDATION_ERROR`、`400 MODEL_PROBE_FAILED`、`401 UNAUTHORIZED`、`403 FORBIDDEN`、`404 NOT_FOUND`、`409 CONFLICT`、`500 INTERNAL_ERROR`。`MODEL_PROBE_FAILED` 的 `details` 可包含安全字段 `probeStatus`、`probeLatencyMs`、`probeMessage`，调用方可将 `probeMessage` 展示给用户；不得把服务端堆栈、API Key 或原始上游响应展示给用户。

## 4. curl 示例

```bash
curl --request POST 'http://localhost:8080/api/v1/models' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --header 'Accept: application/json' \
  --data '{"name":"Vision Explore","provider":"company-gateway","model":"vision-explore","type":"multimodal","contextWindow":65536,"accessUrl":"https://gateway.example.com/v1","apiKey":"<API_KEY>","capabilities":["text-input","image-input"],"description":"多模态探索模型","enabled":true,"isDefault":false}'
```

```http
HTTP/1.1 201 Created
Content-Type: application/json

{"id":2,"name":"Vision Explore","provider":"company-gateway","model":"vision-explore","type":"multimodal","contextWindow":65536,"capabilities":["text-input","image-input"],"description":"多模态探索模型","enabled":true,"isDefault":false,"accessUrl":"https://gateway.example.com/v1","apiKeyConfigured":true,"apiKeyMasked":"••••••••-KEY","probeStatus":"success","probeLatencyMs":128,"probeAt":"2026-12-03T08:00:00Z","probeMessage":"模型连接正常","probedCapabilities":["text-input"]}
```
