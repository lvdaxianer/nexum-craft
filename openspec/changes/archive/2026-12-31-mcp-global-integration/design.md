# Design

## Context

当前 MCP 页面只使用前端 seed 数据，Spring 后端没有 MCP 领域模块；Nexum Runtime 已通过 `nexum-ai 1.4.0` 提供 `McpServerConfig`、`McpRegistry`、`NexumMcpRuntime` 和 MCP 工具目录能力，但 Runtime 还没有从平台配置同步全局 MCP。现有平台已具备 Skill 的版本化资源、审核、权限、审计、稳定错误契约和 Runtime 桥接模式。

## Goals / Non-Goals

**Goals:**

- 持久化平台级 MCP 配置和版本，审核通过自动进入全局有效集合。
- 为 JSON/YAML 配置提供服务端校验、SSRF/命令注入防护、敏感值引用和安全摘要。
- 通过 Runtime 专用接口和 revision 同步，使同一平台的所有 Agent 使用同一份全局 MCP 工具集合。
- 为 MCP 连接提供 bounded timeout、有限重试、单服务隔离、last-known-good 和可恢复状态。
- 让 MCP 广场真实支持上传、审核、启停、删除和全局可用状态展示。

**Non-Goals:**

- 本期不上传或执行 MCP 源码包，不实现插件打包市场。
- 本期不提供项目/工作区级 MCP 授权或用户自助 OAuth 流程。
- 本期不把 MCP 工具复制到 Spring；工具调用始终由 Nexum Runtime 完成。
- 本期不改变既有 Skill、Session 权限或 Agent 会话协议的业务语义。

## Decisions

### 1. 使用平台中央注册表，Runtime 按 revision 同步

Spring 保存 MCP 逻辑资源、不可变版本和 `configJson` 安全配置；`APPROVED + enabled + current` 是唯一可同步集合。审核事务只更新数据库状态和平台 revision，不在事务内探测或连接外部 MCP。Runtime 通过带平台 scope 的内部接口拉取集合，revision 未变化时跳过重建。

相比每个 Agent 实时查询平台，中央注册表能让全局语义、审计、撤回和重启恢复保持一致；相比生成 Runtime 插件，它直接匹配 `nexum-ai` 的 MCP 生命周期，不需要动态编译或安装代码。

### 2. 复用 nexum-ai 原生 MCP 生命周期

Runtime 使用 `McpServerConfig` 将平台配置转换为 `http` 或 `stdio` 配置，并以 `{ kind: "global" }` 注册到 `NexumMcpRuntime`/`McpRegistry`。HTTP 配置使用 `url`、`headers` 和 `protocol: "auto"`，兼容 SSE/Streamable HTTP；stdio 配置使用不可变 `command`、`args`、可选 `cwd` 和受控 `env`。工具发现使用 Runtime 原生 MCP catalog，不新增自定义 Tool Resolver。

同步器维护 `serverId -> configFingerprint` 的内存快照。配置变化时先验证完整新集合，再批量计算新增、替换和删除项；对每个变化项调用注册/禁用/移除操作，失败项隔离并保留未变化的健康项。每次同步都有整体 deadline，连接错误按 `invalid_config`、认证失败、超时/连接失败分类，只有后者进行有限指数退避。

### 3. 后端资源模型采用逻辑资源 + 版本

新增 MCP 逻辑资源表与 MCP 版本表：逻辑资源包含平台 ID、规范化名称、当前版本、生命周期、锁版本、创建/更新时间和删除标记；版本包含原始文件名、内容类型、大小、SHA-256、结构化安全配置、审核字段、版本号和 `current` 标记。数据库唯一约束保证同一平台活动资源的稳定 ID/名称规则，乐观锁保护审核和启停并发。

原始 JSON/YAML 只用于受控存储和版本下载/详情；列表与审计仅使用摘要字段。配置解析在事务前完成，解析结果通过 bounded size 校验后才进入短事务；失败时不产生可见资源或成功审计。

### 4. 配置安全边界

- JSON/YAML 统一解析到白名单字段，不接受任意扩展字段覆盖状态、平台或审核字段。
- HTTP 只允许配置的 HTTP(S) 协议，使用 `nexum-ai` 的 unsafe hostname 检查并叠加平台环境 allowlist，阻断 localhost、回环、链路本地和保留地址 SSRF。
- stdio 不经过 shell；`command` 和每个 `args` 都是独立参数，命令、工作目录和环境变量按平台 allowlist/长度限制校验。
- `headers`/`env` 的敏感值只接受 `${ENV_NAME}` 引用，Runtime 在本进程环境中解析；原始值不写入前端、审计和日志。
- Runtime active-config 响应只面向内部 Runtime Token，带 `platformId` scope 和 revision；浏览器管理 Token 不能访问该路径。

### 5. API 与权限

浏览器管理 API 按 `/api/v1/mcps` 资源建模：`POST` 上传、`GET` 分页、`POST /{id}/review` 审核、`POST /{id}/enabled` 启停、`DELETE /{id}` 删除；写入 body 只承载资源变更字段，版本/分页/筛选使用 body/query 的稳定契约。Runtime 使用独立的内部 `GET /api/v1/runtime/mcps/active`，通过 Runtime Token 和平台 scope 返回 active-config。

管理写操作复用现有 MCP 菜单权限并增加明确的管理/审核授权检查；所有查询和变更在 repository/service 层带 `platformId`。成功变更递增 revision 并记录审计事件。审核、启停、删除通过 `resourceLockVersion` 做 compare-and-set，重复请求只产生一个状态效果。

### 6. 前端交互

MCP store 使用真实 API 的分页状态；列表按稳定 ID merge 成功的审核/启停响应，不因单行状态变化整页重载。上传对话框保留已选配置，在校验/网络失败时显示可操作错误和重试；提交期间禁用重复操作并保留表单。待审核列表支持审核意见，审核成功后更新当前行并显示“全局可用”；删除需要显式确认。

## Risks / Trade-offs

- [外部 MCP 卡死] → 每个连接和同步拥有连接/读取/整体 timeout、有限退避和隔离；Runtime 保留 last-known-good。
- [审核后误开放] → 只有 `APPROVED + enabled + current` 且平台 scope 匹配的配置进入内部接口；状态转换带乐观锁。
- [SSR​​F 或命令注入] → URL/hostname/command/args/env 全部服务端白名单校验，不使用 shell 拼接；增加恶意配置测试。
- [Runtime 与平台短暂不一致] → revision + 完整集合校验；同步失败不覆盖旧注册表并展示 degraded。
- [多个 MCP 工具名冲突] → 工具来源绑定包含 server ID；目录加载保留 MCP server/tool 绑定，冲突返回稳定不可用状态而不覆盖健康工具。
- [敏感配置轮换] → 通过环境变量引用，不把 secret 存入资源版本；轮换后由 Runtime 下一轮连接刷新，缺失时只标记 credential_missing。
- [stdio 环境差异] → 平台配置声明 Runtime 允许的 command/cwd；启动前校验失败的 MCP 单独失败，不影响其他 MCP。

## Migration Plan

1. 先部署向后兼容的数据库迁移、管理 API、Runtime active-config API 和前端代码；无 MCP 数据时现有 Agent 行为不变。
2. 启动 Runtime 时 active-config 为空也视为健康；首次同步成功后再注册已审核 MCP。
3. 通过管理页面上传并审核 MCP；审核通过自动进入全局集合，观察同步/连接状态和审计记录。
4. 回滚时停用所有 MCP 并停止 Runtime 同步开关；数据库资源保留，恢复新版本后可以从 revision 重新同步，不删除历史配置。

## Open Questions

无。MCP 配置格式、审核后自动全局生效、平台级 scope、Runtime 同步方式和安全引用规则已在 proposal/spec 中确定。
