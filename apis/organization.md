# 组织目录 REST API

## 1. 模块概览与覆盖范围

| 项目 | 内容 |
| --- | --- |
| 业务模块 | 组织目录（`organization`） |
| 文档路径 | `apis/organization.md` |
| 模块职责 | 查询当前私有化平台的部门树、用户、角色和权限目录 |
| 基础 URL / 版本 | `https://<platform-host>/api/v1` |
| 通用认证与约定 | 所有端点需要 `Authorization: Bearer <ACCESS_TOKEN>`，并同时满足对应叶子菜单权限；平台范围由服务端配置确定，客户端不能通过参数切换平台。分页字段固定为 `items/page/pageSize/total/totalPages`。组织查询、组织写入和权限目录还需要 `platform:user:manage`。 |

### 1.1 对外 Controller/route 覆盖表

| Controller / 路由归属 | 对外端点 | 文档章节 | 覆盖状态 |
| --- | --- | --- | --- |
| `OrganizationQueryController` | `GET /api/v1/organization/departments` | [部门树分页](#21-部门树分页) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/users` | [用户分页](#22-用户分页) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/roles` | [角色分页](#23-角色分页) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/roles/{roleId}/permissions` | [角色权限读取](#43-角色权限读取) | 已覆盖 |
| `OrganizationQueryController` | `GET /api/v1/organization/permissions` | [权限分页](#5-权限分页) | 已覆盖 |
| `OrganizationCommandController` | `POST /api/v1/admin/users` | [创建用户](#61-创建用户) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/users/{userId}` | [编辑用户](#611-编辑用户) | 已覆盖 |
| `OrganizationCommandController` | `DELETE /api/v1/admin/users/{userId}` | [逻辑删除用户](#612-逻辑删除用户) | 已覆盖 |
| `OrganizationCommandController` | `PATCH /api/v1/admin/users/{userId}/status` | [变更用户状态](#62-变更用户状态) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/users/{userId}/roles/{roleId}` | [分配用户角色](#63-分配用户角色) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/roles/{roleId}/permissions` | [替换角色权限](#64-替换角色权限) | 已覆盖 |
| `OrganizationCommandController` | `POST /api/v1/admin/departments` | [创建部门](#65-创建部门) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/departments/{departmentId}` | [更新部门](#66-更新部门) | 已覆盖 |
| `OrganizationCommandController` | `DELETE /api/v1/admin/departments/{departmentId}` | [逻辑删除部门](#67-逻辑删除部门) | 已覆盖 |
| `OrganizationCommandController` | `POST /api/v1/admin/roles` | [创建角色](#68-创建角色) | 已覆盖 |
| `OrganizationCommandController` | `PUT /api/v1/admin/roles/{roleId}` | [更新角色](#69-更新角色) | 已覆盖 |
| `OrganizationCommandController` | `DELETE /api/v1/admin/roles/{roleId}` | [逻辑删除角色](#610-逻辑删除角色) | 已覆盖 |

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
| 权限要求 | 已认证用户、`menu:departments` 菜单权限和 `platform:user:manage` |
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
| 权限要求 | 已认证用户、`menu:users` 菜单权限和 `platform:user:manage`；部门主键必须属于服务端当前平台 |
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

成功返回 `200 OK`，`items` 项包含 `id`、`name`、`username`、`email`、`departmentId`、`departmentName`、`roleName`、`roleNames`、`roleIds`、`status` 和 `lastActive`。历史迁移用户的 `email` 可能为空；新建或编辑用户时邮箱必填。`status` 为 `active` 或 `disabled`；当前阶段 `lastActive` 未计算时为空字符串。被逻辑删除的用户不会出现在目录中。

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
      "roleIds": [],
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
| 权限要求 | 已认证用户、`menu:roles` 菜单权限和 `platform:user:manage`；结果仅包含当前平台 |
| 幂等性 | 幂等只读请求 |
| 版本 | `/api/v1` |

### 4.2 请求与响应

```http
GET https://<platform-host>/api/v1/organization/roles?page=1&pageSize=20
```

查询参数为通用分页参数；路径参数、请求体、表单参数和 Cookie 不适用。成功返回 `200 OK`，`items` 项包含 `id`、`code`、`name`、`description`、`builtIn`、`scope`、`permissionCount`、`memberCount` 和 `accent`。`permissionCount` 与 `memberCount` 按当前平台关联表实时统计。

### 4.3 角色权限读取

```http
GET https://<platform-host>/api/v1/organization/roles/{roleId}/permissions
```

接口需要已认证、`menu:roles` 菜单权限和 `platform:user:manage`；`roleId` 必须属于服务端当前平台。成功返回 `200 OK`，响应为 `{"roleId":"...","permissionIds":["..."]}`。角色不存在或不属于当前平台返回 `404 NOT_FOUND`。

## 5. 权限分页

### 5.1 接口概览

| 项目 | 内容 |
| --- | --- |
| 接口名称 | 查询权限目录 |
| 接口用途 | 查询当前平台可用的权限编码和说明 |
| 业务场景 | 管理员配置角色权限前读取权限目录 |
| 权限要求 | 已认证用户、`menu:roles` 菜单权限和 `platform:user:manage` |
| 幂等性 | 幂等只读请求 |
| 版本 | `/api/v1` |

### 5.2 请求与响应

```http
GET https://<platform-host>/api/v1/organization/permissions?page=1&pageSize=20
```

查询参数为通用分页参数；路径参数、请求体、表单参数和 Cookie 不适用。成功返回 `200 OK`，`items` 项包含 `id`、`code`、`name`、`description`、`type`、`route`、`groupCode` 和 `groupName`。

`type` 为 `MENU` 或 `ACTION`。菜单权限仅返回固定叶子菜单编码，并带有对应路由和父分组元数据；父分组不会作为独立权限记录返回。功能权限的 `route`、`groupCode` 和 `groupName` 均为空字符串。

```json
{
  "id": "7",
  "code": "menu:projects",
  "name": "项目",
  "description": "项目菜单",
  "type": "MENU",
  "route": "/projects",
  "groupCode": "platform",
  "groupName": "工作空间"
}
```

## 6. 组织管理写接口

所有写接口均需要 `Authorization: Bearer <ACCESS_TOKEN>`、对应的叶子菜单权限和 `platform:user:manage`。写入成功后由服务端产生审计记录；密码只保存不可逆摘要，不返回或写入日志。重复的角色分配和相同状态更新是幂等成功。

### 6.1 创建用户

```http
POST https://<platform-host>/api/v1/admin/users
Content-Type: application/json
```

```json
{
  "username": "alice",
  "password": {
    "keyId": "<KEY_ID>",
    "encryptedKey": "<BASE64_RSA_CIPHERTEXT>",
    "iv": "<BASE64_AES_GCM_IV>",
    "ciphertext": "<BASE64_AES_GCM_CIPHERTEXT>"
  },
  "displayName": "Alice",
  "email": "alice@example.com",
  "departmentId": 2,
  "roleIds": [3]
}
```

成功返回 `201 Created` 和用户摘要；`email` 必填且必须是有效邮箱；用户名重复返回 `409 CONFLICT`，部门或角色不属于当前平台返回 `404 NOT_FOUND`。密码必须使用认证文档定义的应用层加密对象，明文字符串返回 `400 PASSWORD_ENCRYPTION_REQUIRED`。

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

成功返回 `200 OK`：`{"roleId":3,"permissionIds":[7,8]}`。提交空数组表示清空权限；权限或角色不属于当前平台返回 `404 NOT_FOUND`。内置平台管理员角色及其权限不可修改，返回 `409 ORGANIZATION_BUILT_IN_IMMUTABLE`。

### 6.5 创建部门

```http
POST /api/v1/admin/departments
Content-Type: application/json
```

```json
{"parentId":null,"name":"研发中心","sortOrder":1}
```

成功返回 `201 Created` 和部门摘要；同平台同名部门返回 `409 CONFLICT`，父部门不属于当前平台返回 `404 NOT_FOUND`。

### 6.6 更新部门

```http
PUT /api/v1/admin/departments/{departmentId}
Content-Type: application/json
```

请求体与创建部门相同。成功返回 `200 OK`；目标部门、父部门不存在或跨平台返回 `404 NOT_FOUND`。

### 6.7 逻辑删除部门

```http
DELETE /api/v1/admin/departments/{departmentId}
```

部门会被标记为删除并从活动目录隐藏，历史审计保留。存在活动子部门或直接成员时返回 `409 ORGANIZATION_DELETE_BLOCKED`。

### 6.8 创建角色

```http
POST /api/v1/admin/roles
Content-Type: application/json
```

```json
{"code":"reviewer","name":"评审成员","description":"只读评审角色"}
```

成功返回 `201 Created` 和角色摘要；同平台活动角色编码重复返回 `409 CONFLICT`。

### 6.9 更新角色

```http
PUT /api/v1/admin/roles/{roleId}
Content-Type: application/json
```

```json
{"code":"reviewer","name":"高级评审成员","description":"更新后的描述"}
```

成功返回 `200 OK`；目标角色不存在或不属于当前平台返回 `404 NOT_FOUND`。内置平台管理员角色不可修改，返回 `409 ORGANIZATION_BUILT_IN_IMMUTABLE`。

### 6.10 逻辑删除角色

```http
DELETE /api/v1/admin/roles/{roleId}
```

删除只允许非内置且没有成员关系的角色，返回 `200 OK`。角色权限和用户角色历史关系不物理删除；内置角色返回 `409 ORGANIZATION_BUILT_IN_PROTECTED`，仍有成员返回 `409 ORGANIZATION_DELETE_BLOCKED`。

### 6.11 编辑用户

```http
PUT https://<platform-host>/api/v1/admin/users/{userId}
Content-Type: application/json
```

请求体：

```json
{
  "displayName": "Alice Chen",
  "email": "alice@example.com",
  "departmentId": "<DEPARTMENT_ID>",
  "roleIds": ["<ROLE_ID>"],
  "password": {
    "keyId": "<KEY_ID>",
    "encryptedKey": "<BASE64_RSA_CIPHERTEXT>",
    "iv": "<BASE64_AES_GCM_IV>",
    "ciphertext": "<BASE64_AES_GCM_CIPHERTEXT>"
  }
}
```

`displayName` 和 `email` 必填，邮箱必须有效且最长 320 个字符；`departmentId`、`roleIds` 必须属于当前平台；`password` 可省略，省略表示保留原密码，填写时必须是加密对象并满足平台密码策略。用户名不在请求体中，不能通过该接口修改。成功返回 `200 OK` 和用户摘要；跨平台资源返回 `404 NOT_FOUND`，明文密码返回 `400 PASSWORD_ENCRYPTION_REQUIRED`，密码不合规返回 `400 PASSWORD_POLICY_VIOLATION`，移除内置角色返回 `409 ORGANIZATION_BUILT_IN_PROTECTED`。

请求头：必须携带 `Authorization: Bearer <ACCESS_TOKEN>` 和 `Content-Type: application/json`；请求 Cookie、幂等键和表单参数不适用。

### 6.12 逻辑删除用户

```http
DELETE https://<platform-host>/api/v1/admin/users/{userId}
```

删除是逻辑删除，成功返回 `200 OK` 且 `data` 为 `null`。服务端会撤销目标用户全部会话、移除活动角色关系、从目录和登录流程排除用户，并保留用户实体和 `USER_DELETED` 审计记录。内置平台管理员和当前操作者不可删除，返回 `409 ORGANIZATION_BUILT_IN_PROTECTED`；用户不存在或不属于当前平台返回 `404 NOT_FOUND`。

请求头：必须携带 `Authorization: Bearer <ACCESS_TOKEN>`；请求体、请求 Cookie、幂等键和表单参数不适用。重复删除已删除用户返回 `404 NOT_FOUND`。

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
| `409` | `ORGANIZATION_BUILT_IN_IMMUTABLE` | 内置平台管理员角色及其权限不可修改 | 创建或修改普通角色 |
| `409` | `ORGANIZATION_BUILT_IN_PROTECTED` | 内置平台管理员或当前操作者不可删除 | 选择普通用户 |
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
  --data '{"username":"alice","password":{"keyId":"<KEY_ID>","encryptedKey":"<BASE64_RSA_CIPHERTEXT>","iv":"<BASE64_IV>","ciphertext":"<BASE64_CIPHERTEXT>"},"displayName":"Alice","departmentId":2,"roleIds":[3]}'
```

### 8.3 禁用用户 curl

```bash
curl --request PATCH 'https://<platform-host>/api/v1/admin/users/10/status' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"status":"DISABLED"}'
```

### 8.4 编辑用户 curl

```bash
curl --request PUT 'https://<platform-host>/api/v1/admin/users/<USER_ID>' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Content-Type: application/json' \
  --data '{"displayName":"Alice Chen","departmentId":"<DEPARTMENT_ID>","roleIds":["<ROLE_ID>"],"password":{"keyId":"<KEY_ID>","encryptedKey":"<BASE64_RSA_CIPHERTEXT>","iv":"<BASE64_IV>","ciphertext":"<BASE64_CIPHERTEXT>"}}'
```

成功响应示例：

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": {
    "id": "<USER_ID>",
    "name": "Alice Chen",
    "username": "alice",
    "roleIds": ["<ROLE_ID>"],
    "status": "active"
  }
}
```

### 8.5 逻辑删除用户 curl

```bash
curl --request DELETE 'https://<platform-host>/api/v1/admin/users/<USER_ID>' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

成功响应示例：

```json
{"code":"OK","message":"操作成功","data":null}
```

服务端始终从部署配置取得平台范围，不信任客户端提交的 platform 参数；当前写接口不需要 `Idempotency-Key`，幂等语义由资源唯一约束和事务保证。
