# MCP 全局管理 API

MCP 配置由平台管理员上传并审核。配置通过审核后自动成为当前平台所有 Agent 的全局 MCP 工具集，不需要项目或工作区再次授权。配置未通过审核、被停用或被删除时，Runtime 的下一次同步会将其移出工具集。

除 `204 No Content` 外，JSON 成功响应统一使用 [`code/message/data` envelope](./response-contract.md)。所有接口都按平台范围查询，服务端不会接受请求体中的 `platformId`、`enabled` 或生命周期字段。

## 1. 上传配置

`POST /api/v1/mcps`

需要 `menu:marketplace:mcp` 和 `platform:mcp:manage` 权限。请求使用 `multipart/form-data`，字段名为 `file`，支持 `.json`、`.yaml` 和 `.yml`，大小上限 256 KiB。

配置只允许以下字段：

```json
{
  "name": "weather",
  "description": "weather tools",
  "transport": "http",
  "url": "https://mcp.example.com/sse",
  "headers": {"Authorization": "${MCP_TOKEN}"}
}
```

`transport` 为 `http` 时只允许 `http`/`https` 地址，拒绝用户信息、回环/链路本地/私有 IP、`localhost`、`.local` 和 `.internal` 主机；敏感 Header 必须是 `${ENV_NAME}` 引用。`transport` 为 `stdio` 时使用 `command`、`args`、`cwd` 和 `env`，命令不得包含 Shell 拼接符、空格或路径穿越片段，敏感环境变量只能引用 `${ENV_NAME}`。

成功返回 `201`，资源状态为 `PENDING`、`enabled=false`。同名配置会生成递增版本，并使新版本重新进入待审核状态；如果同名资源之前被逻辑删除，重新上传会恢复该逻辑资源后再创建待审核版本，逻辑删除记录不占用活动名称唯一名额。服务端保存脱敏配置引用和 SHA-256 摘要，不保存访问令牌明文。

## 2. 查询、审核和停用

- `GET /api/v1/mcps?status=PENDING&keyword=weather&page=1&pageSize=20`：按平台分页查询安全摘要，`pageSize` 最大 100。
- `POST /api/v1/mcps/{id}/review`：审核当前版本。
- `POST /api/v1/mcps/{id}/enabled`：停用或重新启用已审核资源。
- `DELETE /api/v1/mcps/{id}?resourceLockVersion=1`：删除已停用资源。

审核请求示例：

```json
{
  "decision": "APPROVE",
  "resourceLockVersion": 0
}
```

驳回时使用 `decision=REJECT` 并提供 `comment`。通过审核会在同一事务内将资源置为 `APPROVED`、`enabled=true` 并推进平台 revision；资源随即进入全局 active-config。停用会置为 `DISABLED` 并推进 revision。所有变更要求客户端携带当前 `resourceLockVersion`，过期版本返回 `MCP_VERSION_CONFLICT`。

## 3. Runtime 全局配置

`GET /api/v1/runtime/mcps/active`

Runtime 使用平台身份访问。响应只包含当前平台中同时满足以下条件的版本：`reviewStatus=APPROVED`、`enabled=true`、`deleted=false`、版本为当前版本。响应包含平台 `revision` 与 `servers`，不包含审核意见、明文凭据或项目/工作区授权信息。

```json
{
  "platformId": "platform-a",
  "revision": 3,
  "servers": [
    {
      "id": "...",
      "name": "weather",
      "version": 1,
      "transport": "HTTP",
      "url": "https://mcp.example.com/sse",
      "headers": {"Authorization": "${MCP_TOKEN}"},
      "command": "",
      "args": [],
      "cwd": "",
      "env": {}
    }
  ]
}
```

Runtime 应按 revision 做幂等同步，并以最后一次成功配置作为 last-known-good；单个 MCP 连接失败不得阻断其他 MCP 或 Agent 会话。平台范围是数据访问边界，不能通过资源 ID 读取另一个平台的 MCP。

## 4. 错误码

| 错误码 | HTTP | 含义 |
| --- | ---: | --- |
| `MCP_INVALID_RESOURCE` | 400 | JSON/YAML、传输协议或安全边界不合法 |
| `MCP_NOT_FOUND` | 404 | 资源不存在或不属于当前平台 |
| `MCP_INVALID_STATE` | 409 | 当前生命周期不允许该操作 |
| `MCP_VERSION_CONFLICT` | 409 | 资源已被其他操作更新 |
| `MCP_RUNTIME_UNAUTHORIZED` | 401 | Runtime 内部身份无效 |
