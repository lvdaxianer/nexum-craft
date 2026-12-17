# Design: 密码应用层加密与用户创建校验

## 目标

在不假设传输层一定使用 HTTPS 的情况下，避免登录、创建用户和修改密码请求直接携带可复用的原始密码；同时让前端在提交前明确提示服务端已有的密码策略，避免把可预防的错误显示成笼统的参数校验失败。

## 方案

采用“RSA-OAEP 包裹 AES-GCM 会话密钥”的混合加密协议：

1. `GET /api/v1/auth/password-key` 返回当前 `keyId`、`RSA-OAEP-256` 算法标识和 base64 编码的 SPKI 公钥。公钥可以匿名读取；私钥只从部署环境或密钥管理系统注入。
2. 浏览器为每次密码提交生成随机 AES-256-GCM 密钥、12 字节 IV 和 128 位 nonce，组成 `{password, issuedAt, nonce}` JSON 明文。
3. 浏览器使用 AES-GCM 加密该明文，再用服务端 RSA-OAEP/SHA-256 公钥加密 AES 密钥。业务请求的 `password` 字段变为 `{keyId, encryptedKey, iv, ciphertext}`，业务请求中不出现原始密码。
4. 服务端校验结构和大小后解密，确认 keyId 是当前密钥、`issuedAt` 在 ±5 分钟窗口内，并以 SHA-256 摘要原子消费 nonce。之后才调用既有 PasswordPolicy 和 PasswordEncoder。

选择混合加密而不是直接 RSA 加密密码，是因为密码策略允许最多 128 个 Unicode 字符，直接 RSA 明文长度受限；AES-GCM 同时提供机密性和完整性，RSA 只承担小密钥的密钥交换。

## 后端边界

- 新增 `PasswordEncryptionProperties`：私钥配置、keyId、时间窗口和清理窗口。`prod` profile 缺少私钥时启动失败；`dev/test` 可生成进程内临时密钥，避免将开发私钥写入仓库。
- 新增 `PasswordEncryptionService`：生成公钥响应、解密载荷、校验时间和 nonce。服务不记录密码、密文、私钥或解密异常原文。
- 新增 `password_encryption_nonce` 表，保存 `nonce_hash`、`expires_at`、`created_at`，以 nonce 摘要唯一约束实现并发防重；定时清理过期记录。
- `LoginRequest`、`CreateUserRequest`、`UpdateUserRequest` 使用同一 `EncryptedPassword` 值对象。密码解密统一在服务边界完成，认证和组织服务继续复用现有策略及摘要逻辑。
- 新增稳定错误码：`PASSWORD_ENCRYPTION_REQUIRED`、`PASSWORD_ENCRYPTION_INVALID`、`PASSWORD_ENCRYPTION_EXPIRED`、`PASSWORD_ENCRYPTION_REPLAYED`。错误响应只包含现有 `errorCode/message/traceId/details` 契约。

## 前端边界

- 新增无框架依赖的 `password-crypto.ts`，封装公钥获取缓存、SPKI 导入、RSA-OAEP/AES-GCM 加密和 base64url/base64 转换；每次调用都生成新的 key、IV、nonce。
- 登录 API 在发送前获取公钥并转换 payload；人员创建/编辑 API 在同一适配层转换密码。Mock transport 使用确定性安全形状，不要求真实网络或 Web Crypto 私钥。
- 登录页和人员抽屉增加 12–128 位提示/校验，提交期间禁用按钮，公钥或保存失败时保留表单并显示可重试错误。密码仅保留在当前表单内存，成功后清空。
- 现有 HTTP transport 继续负责 `fetch` 和统一错误归一化；不在 transport 层记录或拼接密码。

## API 兼容与迁移

- `/auth/password-key` 是新增匿名 GET 接口。
- `/auth/login`、`/admin/users`、`/admin/users/{userId}` 的密码字段是 BREAKING 变更；旧的字符串密码请求明确拒绝，不提供明文兼容分支。
- 数据库新增 V41，PostgreSQL 和 H2 迁移保持同一结构；部署先执行迁移再启用新前端。
- 现有内置管理员初始化仍在服务端直接使用配置密码并摘要，不经过 HTTP 加密协议；这避免启动自举链路依赖本身的网络端点。

## 错误与恢复

- 公钥获取失败、加密失败、密钥轮换不匹配、过期和重放都映射为可分支处理的稳定错误。
- 前端请求失败不关闭抽屉、不清空输入、不刷新列表；用户可修正密码或点击重试。
- nonce 先原子占用再执行密码策略；策略失败会消耗该 nonce，避免攻击者重复利用同一载荷试探策略。
- 服务端只记录安全事件和 traceId，密码安全失败不输出密码、密文、私钥、堆栈或请求体。

## 测试策略

- 后端单测覆盖：有效混合载荷、明文拒绝、未知 key、格式错误、时间漂移、nonce 并发重复、过期清理、密码策略失败无写入、登录失败无会话。
- 后端集成测试覆盖：公钥端点、登录/创建/更新接口契约、错误响应和 PostgreSQL/H2 V41 迁移。
- 前端单测覆盖：每次加密使用新 nonce、请求不含明文、登录和用户 API 转换、12 位校验、提交中禁用、失败保留输入和 Mock 模式。
- 完成 Maven/Node 全量测试、静态检查、API 文档覆盖检查、OpenSpec 验证和敏感信息扫描。
