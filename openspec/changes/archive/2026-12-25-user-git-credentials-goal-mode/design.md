# Design

## Context

See `proposal.md` for motivation and the delta specs for externally visible behavior. 当前平台通过 `HttpNexumSessionGateway` 创建项目/快速会话 Runtime Session，旧交付流程还通过 `DeliveryNexumBridgeService` 转发浏览器的 Session 创建请求。项目仓库配置只保存来源、分支和目标目录，源码准备目前主要依赖 Runtime Agent 的初始指令。

本变更需要同时保持平台、用户和工作区边界，并处理私钥/Token 这类高敏感数据。项目初始化已经有幂等检查点和多仓库状态模型，因此 Git 凭据解析和来源准备必须接入现有恢复链路，而不能把密钥写入项目配置或 Runtime Session。

## Goals / Non-Goals

**Goals:**

- 所有受控 Runtime Session 创建入口都强制启用 Goal Mode。
- 以 `platformId + userId` 为边界提供个人 Git 凭据管理。
- 支持 SSH 私钥认证和 HTTPS 用户名/Token 认证，并使用 Git 地址前缀确定性匹配。
- 由平台服务端在项目初始化阶段执行受控 Clone，保存逐仓库状态并支持只重试失败仓库。
- 将个人 Git 凭据入口放入头像菜单，且不改变平台管理员设置的权限语义。

**Non-Goals:**

- 本变更不允许用户之间共享凭据，也不提供管理员读取用户私钥的能力。
- 不把凭据注入浏览器、Runtime 环境变量、会话 Prompt 或项目数据库。
- 不实现完整的 Git push/pull 账户代理；本期先保证项目初始化和失败重试的 Clone。
- 不通过 `StrictHostKeyChecking=no` 或把 Token 拼入远程 URL 绕过安全校验。

## Decisions

### 1. 在所有服务端 Session 创建边界强制设置 Goal Mode

`HttpNexumSessionGateway` 统一为服务端创建请求写入 `goalMode=true`；`DeliveryNexumBridgeService` 对浏览器请求进行 JSON 重写并覆盖同名字段。这样项目、快速会话和旧交付入口都遵守相同不变量，客户端无法通过传入 `false` 绕过。

备选方案：只在前端 ChatSurface 初始化时打开开关。拒绝，因为前端无法覆盖项目初始化和旧交付入口，也不能保证所有调用方一致。

### 2. 凭据使用独立用户级聚合与通用密文服务

新增 Git 凭据实体、仓储、服务和 Controller。数据行同时保存平台与用户标识，敏感字段分别使用现有 `ModelCredentialCipher` 的 AES-GCM 主密钥体系加密；响应模型只输出非敏感元数据和脱敏摘要。凭据服务在每个读写入口执行当前主体校验，并将用户过滤下沉到 Repository 查询。

备选方案：把凭据直接挂到 `PlatformUser` 或 `ProjectConfiguration`。拒绝，因为用户可能配置多个 Git 地址范围，项目不能持有或复制个人密钥，用户更换项目时也会产生重复数据。

### 3. 用规范化地址和最长前缀解析凭据

Git 地址解析器负责识别 HTTPS、`ssh://` 和 SCP 风格地址，提取协议、主机和路径并去除末尾 `.git`。匹配候选按路径前缀长度降序、协议兼容和启用状态筛选；同级候选多于一个时返回稳定冲突错误，不随机选择。

备选方案：要求项目保存凭据 ID。拒绝，因为这会让项目配置携带用户敏感关系，也无法自然支持按地址自动映射和凭据轮换。

### 4. 平台服务端执行初始 Clone，凭据只存在于短生命周期进程

新增来源准备服务，在工作区边界内为每个仓库执行参数化 Git 子进程。SSH 使用权限为 `0600` 的临时私钥和受控 `GIT_SSH_COMMAND`；HTTPS 使用临时 AskPass/credential helper，不把凭据写入命令参数或远程 URL。子进程结束后立即清理临时文件，并只持久化 READY/FAILED 状态和安全错误码。

项目初始化按仓库顺序处理，已有有效工作树的 READY 仓库跳过；失败仓库保存错误状态，使用同一幂等键重试时只重试未 READY 的仓库。Runtime Session 创建在来源准备完成后进行，收到的上下文只包含来源、目录、分支和状态。

备选方案：继续让 Runtime Agent 在 Prompt 中执行 Clone，并向 Runtime 注入环境变量。拒绝，因为 Agent 可以读取环境或命令输出，失败重试难以与项目幂等检查点一致，且扩大了密钥暴露面。

### 5. 头像菜单只提供个人能力入口，页面承载完整 CRUD

`AppHeader` 的头像 Popover 增加“账号能力 → Git 凭据”入口，路由页面负责列表、表单、启停和删除。删除使用现有确认交互；保存、启停和删除在服务端成功前保持 loading，失败时保留表单和列表上下文。平台设置继续由左侧管理员菜单控制，不与个人凭据复用权限。

## Risks / Trade-offs

- [临时 Git 进程或 helper 泄露凭据] → 不使用 Shell 拼接，凭据不进 argv/URL/日志；临时文件使用受控目录、严格权限并在 finally 清理。
- [SSH 主机校验导致首次 Clone 失败] → 保持严格校验并返回 `GIT_HOST_UNTRUSTED`，后续通过受控主机信任配置解决，不降低校验强度。
- [项目初始化过程中部分仓库成功] → 每仓库持久化状态，保留成功目标，重试只处理失败项。
- [用户删除或停用正在使用的凭据] → 已有工作区不受影响；后续初始化/重试重新解析当前启用凭据并给出明确失败原因。
- [旧项目没有用户凭据映射] → 旧公开仓库继续匿名准备；私有仓库在重试时提示补充当前用户凭据，不改写历史仓库地址。

## Migration Plan

1. 先发布数据库迁移、凭据 API 和服务端脱敏响应，不改变既有公开仓库读取行为。
2. 启用 Goal Mode 强制字段和项目来源准备服务；新项目使用当前用户凭据，历史项目只在重新准备来源时参与匹配。
3. 前端发布头像菜单入口与 Git 凭据页面；用户可先保存凭据，再用原幂等键恢复失败的项目初始化。
4. 回滚时保留已加密凭据和迁移数据，关闭新来源准备入口并恢复旧流程；不删除用户密钥数据，避免回滚造成不可恢复的数据损失。

## Open Questions

无。SSH 主机信任和后续 Git push/pull 代理不改变本次规格，可作为后续独立变更处理。
