# 工作台聚合 REST API

## 1. 资源边界

| 内容 | 契约 |
| --- | --- |
| 基础 URL | `/api/v1` |
| 认证 | Bearer Access Token |
| 数据隔离 | 只聚合当前 `nexum.platform-id` 平台的数据 |
| 数据来源 | 项目、工作区、工作区任务和审计日志持久化表 |
| 空数据 | 返回零值统计和空分页，不返回前端 fixture |
| 菜单权限 | `menu:dashboard`；未配置该叶子菜单时，直接调用接口也返回 `403 FORBIDDEN` |

所有 JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；下文统计对象和分页示例展示 `data` 内层。

## 2. 路由覆盖

| 方法 | 路由 | 说明 |
| --- | --- | --- |
| GET | `/api/v1/dashboard/stats` | 查询当前平台范围内的项目、工作区和活动任务聚合统计 |
| GET | `/api/v1/dashboard/projects?page=1&pageSize=3` | 按稳定 ID 倒序分页查询最近项目摘要 |
| GET | `/api/v1/dashboard/activities?page=1&pageSize=3` | 按创建时间与 ID 倒序分页查询最近平台活动 |

`page` 从 1 开始，`pageSize` 范围为 1–100，缺省值分别为 1 和 3。项目和活动按后端稳定顺序返回，前端不得用 fixture 补齐接口结果。

## 3. 统计响应

`GET /api/v1/dashboard/stats` 成功返回 `200`：

统计接口使用数据库聚合，不加载项目、工作区或任务明细到内存。项目和活动列表则由各自接口独立分页；项目摘要的工作区数量只对当前页项目执行一次批量聚合。

```json
{
  "projectCount": 3,
  "workspaceCount": 7,
  "activeTaskCount": 2
}
```

`activeTaskCount` 只统计 `queued` 和 `processing` 状态的工作区任务。

## 4. 项目摘要响应

`GET /api/v1/dashboard/projects?page=1&pageSize=3` 成功返回 `200`：

```json
{
  "items": [
    {
      "id": 31,
      "name": "订单服务重构",
      "type": "git",
      "workspaceCount": 4,
      "updatedAt": "2026-12-05T08:00:00Z",
      "accent": "#6ee7b7"
    }
  ],
  "page": 1,
  "pageSize": 3,
  "total": 1,
  "totalPages": 1
}
```

项目摘要不重复返回模型密钥；项目详情仍通过项目管理接口查询双模型绑定。

## 5. 活动响应

`GET /api/v1/dashboard/activities?page=1&pageSize=3` 成功返回 `200`：

```json
{
  "items": [
    {
      "id": 72,
      "title": "工作区快照已创建",
      "detail": "workspace / 41 · 快照已创建",
      "timestamp": "12 分钟前",
      "tone": "accent"
    }
  ],
  "page": 1,
  "pageSize": 3,
  "total": 1,
  "totalPages": 1
}
```

动态来自当前平台审计记录，按 `createdAt DESC, id DESC` 排序。无法识别的操作保留为“平台活动已记录”，不会暴露其它平台数据。

## 6. 错误响应

| HTTP | errorCode | 场景 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 页码小于 1 或页大小不在 1–100 |
| 401 | `UNAUTHORIZED` | 缺少或失效 Access Token |
| 500 | `INTERNAL_ERROR` | 聚合查询失败 |

当前平台没有项目、工作区或审计记录时仍返回 `200`；项目和动态分页的 `items` 为空，`total` 为 0，`totalPages` 为 0。

## 7. curl 示例

```bash
curl --request GET 'http://localhost:8080/api/v1/dashboard/stats' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'

curl --request GET 'http://localhost:8080/api/v1/dashboard/projects?page=1&pageSize=3' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>'
```
