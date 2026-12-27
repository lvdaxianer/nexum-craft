# REST API 统一响应契约

## 1. 适用范围

除 `204 No Content`、文件下载、SSE 和透明代理流外，所有 `/api/v1` JSON 成功响应统一使用：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": <业务数据>
}
```

`code` 是稳定的成功码，当前固定为 `OK`；HTTP 状态码仍表达资源级语义，例如创建使用 `201`。`message` 是可观测的通用提示，业务页面应使用 `data`，不应依赖提示文案判断成功。

本文档约束以下已实现的 JSON Controller/route：认证、项目、工作区、工作台、组织目录、模型管理、Skill 广场和交付 API。各模块文档中的 JSON 示例默认展示 `data` 内层业务对象，外层仍按本契约返回。

## 2. 业务数据示例

### 2.1 对象

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": 31,
    "name": "订单服务重构"
  }
}
```

### 2.2 列表

空列表也必须保留数组类型，不返回 `null`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": []
}
```

### 2.3 分页

分页元数据位于 `data` 内层，字段仍为 `items/page/pageSize/total/totalPages`：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "items": [],
    "page": 1,
    "pageSize": 20,
    "total": 0,
    "totalPages": 0
  }
}
```

### 2.4 空业务值与无正文

业务值为空时返回 `data: null`。明确使用 `204 No Content` 的端点（例如删除、退出会话）不返回 JSON body，也不补充成功 envelope。

## 3. 错误与非 JSON 响应

错误响应保持原有根结构，不套入 `data`：

```json
{
  "errorCode": "PROJECT_MODEL_INVALID",
  "message": "项目模型绑定无效",
  "traceId": "trace_example_001",
  "details": {}
}
```

文件下载、SSE 和透明代理响应保持各自的媒体类型、状态码和流式语义，不强行转换为 JSON envelope。

## 4. 前端迁移约定

`frontend/src/api/http-transport.ts` 与 `frontend/src/api/mock-api.ts` 在 transport 边界统一解包一次。业务 API、Pinia store 和页面直接接收 `data` 内层类型：

```ts
const projects = await apiClient.get<ProjectPage>('/projects')
// projects 是 data 内层的分页对象，不是 { code, message, data }
```

业务模块不得再次读取 `.data`，也不得在各自 API 方法中重复判断 `code`。错误仍通过 `ApiError` 暴露 HTTP 状态、错误码和用户提示；详见 [前端 API Transport 契约](./frontend-transport.md)。
