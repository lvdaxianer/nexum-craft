# 组织目录 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 组织目录（`organization`） |
| 文档路径 | `apis/organization.md` |
| 模块职责 | 查询当前私有化平台的部门树、用户、角色和权限目录 |
| 基础 URL / 版本 | `https://<platform-host>/api/v1` |
| 通用认证与约定 | 所有端点需要 `Authorization: Bearer <ACCESS_TOKEN>`；平台范围由服务端配置确定，客户端不能通过参数切换平台。分页字段固定为 `items/page/pageSize/total/totalPages`。角色和权限目录还需要 `platform:user:manage`。 |

### 1.1 对外 Controller/route 覆盖表

| Controller / 路由归属 | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `OrganizationQueryController` | `GET /api/v1/organization/departments` | [部门树分页](#21-部门树分页) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/users` | [用户分页](#22-用户分页) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/roles` | [角色分页](#23-角色分页) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/permissions` | [权限分页](#24-权限分页) | 已覆盖 |
| `OrganizationCommandController` | `POST /api/v1/admin/users` | [创建用户](#61-创建用户) | 已覆盖 |
| `OrganizationCommandController` | `PATCH /api/v1/admin/users/{userId}/status` | [变更用户状态](#62-变更用户状态) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/users/{userId}/roles/{roleId}` | [分配用户角色](#63-分配用户角色) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/roles/{roleId}/permissions` | [替换角色权限](#64-替换角色权限) | 已覆盖 |

写接口需要 `platform:user:manage`；所有资源标识都按服务端当前平台校验。

### 1.2 通用请求约定

| Header | 必填 | 类型/格式 | 示例 | 用途 | 缺失或非法时 |
| --- | --- | --- | --- | --- | --- |
| `Authorization` | 是 | `Bearer <ACCESS_TOKEN>` | `Bearer <ACCESS_TOKEN>` | 会话认证 | 返回 `401 UNAUTHORIZED` |
| `Accept` | 否 | MIME type | `application/json` | 响应媒体类型 | 按客户端默认协商 |
| `X-Trace-Id` | 否 | 受限字符串 | `trace_org_001` | 请求链路关联 | 非法时生成新的 traceId |

请求 Cookie：不适用。查询接口不接收请求体。

所有 JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)；下文分页示例展示 `data` 内层，分页字段仍为 `items/page/pageSize/total/totalPages`。

### 1.3 通用分页约定

| 参数 | 类型 | 必填 | 默认值 | 范围 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `page` | integer | 否 | `1` | `>=1` | 从 1 开始的页码 |
| `pageSize` | integer | 否 | `20` | `1`-`100` | 服务端强制的单页上限 |

## 2. 部门树分页

### 2.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询部门树 |
| 接口用途 | 返回当前平台的部门分页及每个节点的子部门主键 |
| 业务场景 | 组织管理页加载部门架构或刷新目录时调用 |
| 权限要求 | 已认证用户 |
| 幂等性 | 幂等只读请求 |
| 版本 | `/api/v1` |

### 2.2 请求定义

```http
GET https://<platform-host>/api/v1/organization/departments?page=1&pageSize=20
```

路径参数、请求体、表单参数和请求 Cookie：不适用。查询参数为通用分页参数。

### 2.3 响应定义

成功返回 `200 OK`：

```json
{
  "items": [
    {
      "id": 1,
      "name": "研发中心",
      "parentId": null,
      "sortOrder": 1,
      "leadName": "",
      "memberCount": 12,
      "children": [2]
    }
  ],
  "page": 1,
  "pageSize": 20,
  "total": 1,
  "totalPages": 1
}
```

`children` 只包含当前平台内的子部门主键；`leadName` 当前数据模型未设置时为空字符串，后续组织写入阶段再补齐负责人语义。平台无部门时 `items` 为空数组、`total=0`、`totalPages=0`。

失败状态：`401 UNAUTHORIZED` 未认证；`400 VALIDATION_ERROR` 分页参数非法；`500 INTERNAL_ERROR` 未预期服务异常。

## 3. 用户分页

### 3.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询组织用户 |
| 接口用途 | 查询当前平台用户，并可按部门及其所有后代部门筛选 |
| 业务场景 | 选择部门后加载用户表，未传部门时查询平台用户 |
| 权限要求 | 已认证用户；部门主键必须属于服务端当前平台 |
| 幂等性 | 幂等只读请求 |
| 版本 | `/api/v1` |

### 3.2 请求定义

```http
GET https://<platform-host>/api/v1/organization/users?departmentId=1&page=1&pageSize=20
```

| 参数 | 位置 | 类型 | 必填 | 格式/范围 | 说明 |
| --- | --- | --- | --- | --- | --- |
| `departmentId` | query | integer | 否 | 当前平台已存在的主键 | 筛选该部门及后代部门 |
| `page` | query | integer | 否 | `>=1` | 页码 |
| `pageSize` | query | integer | 否 | `1`-`100` | 页大小 |

路径参数、请求体、表单参数和请求 Cookie：不适用。

### 3.3 响应定义

成功返回 `200 OK`，`items` 项包含 `id`、`name`、`username`、`departmentId`、`departmentName`、`roleName`、`roleNames`、`status` 和 `lastActive`。`status` 为 `active` 或 `disabled`；当前阶段 `lastActive` 未计算时为空字符串。

跨平台或不存在的 `departmentId` 返回 `404 NOT_FOUND`，不泄露目标资源是否存在。分页参数非法返回 `400 VALIDATION_ERROR`。

```json
{
  "items": [
    {
      "id": 10,
      "name": "Alice",
      "username": "alice",
      "departmentId": 2,
      "departmentName": "后端组",
      "roleName": "",
      "roleNames": [],
      "status": "active",
      "lastActive": ""
    }
  ],
  "page": 1,
  "pageSize": 20,
  "total": 1,
  "totalPages": 1
}
```

## 4. 角色分页

### 4.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询角色目录 |
| 接口用途 | 查询当前平台的角色编码、名称和内置标识 |
| 业务场景 | 组织管理页展示角色目录 |
| 权限要求 | 已认证用户且具备 `platform:user:manage`；结果仅包含当前平台 |
| 幂等性 | 幂等只读请求 |
| 版本 | `/api/v1` |

### 4.2 请求与响应

```http
GET https://<platform-host>/api/v1/organization/roles?page=1&pageSize=20
```

查询参数为通用分页参数；路径参数、请求体、表单参数和 Cookie 不适用。成功返回 `200 OK`，`items` 项包含 `id`、`code`、`name`、`description`、`builtIn`、`scope`、`permissionCount`、`memberCount` 和 `accent`。当前阶段未建模的展示字段返回空字符串，角色关联计数字段暂返回 `0`，后续角色管理接口实现后补齐。

## 5. 权限分页

### 5.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询权限目录 |
| 接口用途 | 查询当前平台可用的权限编码和说明 |
| 业务场景 | 管理员配置角色权限前读取权限目录 |
| 权限要求 | 已认证用户且具备 `platform:user:manage`；完整权限变更权限将在 3.2 写接口中继续校验 |
| 幂等性 | 幂等只读请求 |
| 版本 | `/api/v1` |

### 5.2 请求与响应

```http
GET https://<platform-host>/api/v1/organization/permissions?page=1&pageSize=20
```

查询参数为通用分页参数；路径参数、请求体、表单参数和 Cookie 不适用。成功返回 `200 OK`，`items` 项包含 `id`、`code`、`name` 和 `description`。

## 6. 组织管理写接口

所有写接口均需要 `Authorization: Bearer <ACCESS_TOKEN>`，并要求 `platform:user:manage`。写入成功后由服务端产生审计记录；密码只保存不可逆摘要，不返回或写入日志。重复的角色分配和相同状态更新是幂等成功。

### 6.1 创建用户

```http
POST https://<platform-host>/api/v1/admin/users
Content-Type: application/json
```

```json
{
  "username": "alice",
  "password": "<PASSWORD>",
  "displayName": "Alice",
  "departmentId": 2,
  "roleIds": [3]
}
```

成功返回 `201 Created` 和用户摘要；用户名重复返回 `409 CONFLICT`，部门或角色不属于当前平台返回 `404 NOT_FOUND`。

### 6.2 变更用户状态

```http
PATCH https://<platform-host>/api/v1/admin/users/10/status
Content-Type: application/json
```

```json
{"status":"DISABLED"}
```

`status` 仅允许 `ENABLED` 或 `DISABLED`，成功返回 `200 OK` 和用户摘要。禁用会撤销目标用户全部现有会话；旧令牌后续返回 `401 SESSION_INVALID`。并发版本冲突返回 `409 CONFLICT`。

### 6.3 分配用户角色

```http
PUT https://<platform-host>/api/v1/admin/users/10/roles/3
Authorization: Bearer <ACCESS_TOKEN>
```

成功返回 `200 OK` 和更新后的用户摘要；重复请求不会产生重复关系，目标用户或角色不属于当前平台返回 `404 NOT_FOUND`。

### 6.4 替换角色权限

```http
PUT https://<platform-host>/api/v1/admin/roles/3/permissions
Content-Type: application/json
```

```json
{"permissionIds":[7,8]}
```

成功返回 `200 OK`：`{"roleId":3,"permissionIds":[7,8]}`。提交空数组表示清空权限；权限或角色不属于当前平台返回 `404 NOT_FOUND`。

## 7. 通用错误响应

```json
{
  "errorCode": "VALIDATION_ERROR",
  "message": "参数校验失败",
  "traceId": "trace_org_002",
  "details": {
    "roles.pageSize": "参数不合法"
  }
}
```

| HTTP 状态码 | 错误码 | 含义 | 调用方处理 |
| --- | --- | --- | --- |
| `400` | `VALIDATION_ERROR` | 分页或参数格式非法 | 修正参数后重试 |
| `401` | `UNAUTHORIZED` | 缺少或无效 Bearer 会话 | 重新登录 |
| `403` | `FORBIDDEN` | 已认证但无权限 | 不要重复提交相同请求 |
| `404` | `NOT_FOUND` | 部门不存在或不属于当前平台 | 清理过期选择，不探测资源 |
| `409` | `CONFLICT` | 用户名、关系或并发版本冲突 | 刷新资源状态后重试 |
| `500` | `INTERNAL_ERROR` | 服务端未预期错误 | 携带 `traceId` 联系管理员 |

## 8. 可运行示例

```bash
curl --request GET 'https://<platform-host>/api/v1/organization/users?departmentId=1&page=1&pageSize=20' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json' \
  --header 'X-Trace-Id: trace_org_001'
```

### 8.2 创建用户 curl

```bash
curl --request POST 'https://<platform-host>/api/v1/admin/users' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"username":"alice","password":"<PASSWORD>","displayName":"Alice","departmentId":2,"roleIds":[3]}'
```

### 8.3 禁用用户 curl

```bash
curl --request PATCH 'https://<platform-host>/api/v1/admin/users/10/status' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"status":"DISABLED"}'
```

服务端始终从部署配置取得平台范围，不信任客户端提交的 platform 参数；当前写接口不需要 `Idempotency-Key`，幂等语义由资源唯一约束和事务保证。
