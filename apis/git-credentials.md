# Git 凭据 API

所有接口都要求当前登录用户身份，但不要求平台菜单权限、组织管理权限或其他账号能力权限。资源范围固定为当前用户所在平台和用户账号；服务端不会提供按用户 ID 查询的入口。普通接口只返回凭据摘要；只有用户明确调用“复制密钥”接口时，才返回当前用户自己的主密钥。

未登录请求返回 `401 UNAUTHORIZED`；已登录但访问其他用户凭据标识的请求返回稳定的 `GIT_CREDENTIAL_NOT_FOUND`，避免泄露资源是否存在。

## Git 提交人身份回退规则

提交路径必须使用当前用户解析后的 Git 提交人身份。`gitName` 和 `gitEmail` 是当前用户的可选覆盖值；任一字段为空时，分别回退到用户管理中的展示名称和邮箱。最终姓名或邮箱仍为空时，平台返回 `GIT_COMMIT_IDENTITY_REQUIRED` 并阻止提交。平台只在受控命令中注入一次性的 `git -c user.name=... -c user.email=...` 参数，不修改共享服务器的全局 Git 配置。

## `GET /api/v1/account/git-identity`

查询当前用户的 Git 提交人覆盖值、用户管理回退值和最终解析值。该接口不返回 Token、私钥或 Passphrase。

响应字段：`gitName`、`gitEmail`（可选覆盖值）、`userDisplayName`、`userEmail`（用户管理值）、`resolvedName`、`resolvedEmail`（提交时使用的最终值）。

## `PUT /api/v1/account/git-identity`

保存当前用户的可选 Git 提交人覆盖值。空字符串或空白会清除对应覆盖值并恢复回退；`gitName` 最多 128 个字符，`gitEmail` 必须是有效邮箱且最多 320 个字符。

```json
{
  "gitName": "Alice Developer",
  "gitEmail": "alice@example.com"
}
```

保存后的响应与 `GET /api/v1/account/git-identity` 相同。接口只作用于当前登录用户，不允许通过请求体指定其它用户。

## `GET /api/v1/account/git-credentials`

返回当前用户的 Git 凭据列表。

响应 `data` 字段为数组，每项包含：

- `id`：凭据标识
- `matchPrefix`：规范化后的 Git 地址前缀
- `type`：`SSH` 或 `HTTPS`
- `username`：Git 账号
- `enabled`：是否参与自动匹配
- `secretConfigured`：私钥或 Token 是否已配置
- `passphraseConfigured`：SSH Passphrase 是否已配置
- `updatedAt`：最后更新时间

## `POST /api/v1/account/git-credentials`

创建个人凭据，返回 `201`。请求字段：

```json
{
  "matchPrefix": "https://git.example.com/team-a/",
  "type": "HTTPS",
  "username": "alice",
  "secret": "token-or-private-key",
  "passphrase": "optional-ssh-passphrase",
  "enabled": true
}
```

`HTTPS` 必须提供 Token，`SSH` 必须提供包含 `PRIVATE KEY-----` 的私钥；`passphrase` 仅适用于 `SSH`。地址支持 HTTPS、`ssh://` 和 SCP 风格，服务端会规范化主机、路径和 `.git` 后缀。

## `PUT /api/v1/account/git-credentials/{id}`

更新个人凭据。`secret` 为空时保留已保存的密文，响应仍只返回摘要。跨用户或不存在的 `id` 返回 `GIT_CREDENTIAL_NOT_FOUND`。

## `POST /api/v1/account/git-credentials/{id}/secret/copy`

复制当前用户自己的主密钥。该接口只支持 HTTPS Token 或 SSH 私钥，不复制 SSH Passphrase。跨用户或不存在的 `id` 返回 `GIT_CREDENTIAL_NOT_FOUND`；目标凭据没有主密钥时返回 `GIT_CREDENTIAL_SECRET_NOT_CONFIGURED`；加密主密钥不可用时返回 `GIT_CREDENTIAL_KEY_UNAVAILABLE`。

### 请求

| 项目 | 内容 |
| --- | --- |
| 认证 | 必须是当前登录用户；不要求菜单或组织权限 |
| Path 参数 | `id`：Git 凭据 UUID |
| Query 参数 | 不适用 |
| Request body | 不适用 |
| Request Cookie | 不适用；认证按项目统一会话/Token 约定处理 |
| 幂等性 | 读取操作；重复调用只返回同一当前密钥，不修改凭据 |
| 缓存 | 响应包含 `Cache-Control: no-store`，调用方不得缓存明文 |

```bash
curl --request POST 'https://api.example.com/api/v1/account/git-credentials/<CREDENTIAL_ID>/secret/copy' \
  --header 'Authorization: Bearer <ACCESS_TOKEN>' \
  --header 'Accept: application/json'
```

### 成功响应

HTTP `200 OK`，响应头包含 `Cache-Control: no-store`。`data` 是主密钥明文；前端应立即写入系统剪贴板，不展示、不写入 Local Storage、不写日志。

```json
{
  "code": "OK",
  "message": "操作成功",
  "data": "<TOKEN_OR_PRIVATE_KEY>"
}
```

### 失败响应

| HTTP 状态码 | 业务错误码 | 含义 |
| --- | --- | --- |
| `400` | `GIT_CREDENTIAL_SECRET_NOT_CONFIGURED` | 凭据没有已保存的主密钥 |
| `401` | `UNAUTHORIZED` | 未登录或会话失效 |
| `404` | `GIT_CREDENTIAL_NOT_FOUND` | 凭据不存在或不属于当前用户 |
| `503` | `GIT_CREDENTIAL_KEY_UNAVAILABLE` | 服务端解密主密钥不可用 |

错误响应沿用平台统一错误结构，包含安全的 `code`、`message`、`details` 和 `traceId`（按统一错误处理器实际返回）。明文密钥不得出现在错误响应、日志或审计内容中。

## `POST /api/v1/account/git-credentials/{id}/enabled`

请求体：

```json
{ "enabled": false }
```

停用的凭据不会参与仓库来源匹配。

## `DELETE /api/v1/account/git-credentials/{id}`

删除个人凭据，成功返回 `204`。

## 自动匹配规则

项目初始化时平台只读取当前用户的启用凭据。HTTPS、`ssh://` 和 SCP 地址先转换为统一的协议、主机和仓库路径；匹配候选按路径前缀长度降序选择。更长的路径优先，同级多个启用凭据会返回 `GIT_CREDENTIAL_CONFLICT`，不会随机选择。

敏感字段使用服务端 `nexum.model.credential-key` 主密钥进行 AES-GCM 加密保存。主密钥缺失时保存或解析凭据返回 `GIT_CREDENTIAL_KEY_UNAVAILABLE`，不会降级为明文。
