# Tasks

## 1. MCP 后端资源、审核与平台 API

- [x] 1.1 **MCP 领域模型与迁移**：新增平台级逻辑资源/不可变版本、状态枚举、配置摘要、乐观锁和全局 revision；完成 JSON/YAML 白名单解析、传输类型校验、URL/stdio 安全校验、敏感值引用校验和平台 scope；只修改 `backend/src/main/java/com/nexumcraft/platform/mcp/**`、相关权限/审计目录和 `backend/src/main/resources/db/migration/**`；不得改动 Skill 业务；验证迁移可在 H2/PostgreSQL profile 执行，领域校验测试覆盖非法配置、SSRF、命令注入、大小限制和跨平台隔离。
- [x] 1.2 **MCP 管理与 Runtime API**：实现上传、分页、审核、启停、删除和 Runtime active-config Controller/Service/Repository；使用稳定错误契约、`platformId` 数据边界、resourceLockVersion compare-and-set、重复请求安全状态转换和受控审计；新增/更新 `apis/mcp-management.md` 覆盖全部公共与内部路由；验证 Controller/Service 测试覆盖 401/403/404/409、幂等审核、分页脱敏、Runtime scope、审计和失败不落成功状态。

## 2. Nexum Runtime 全局 MCP Registry

- [x] 2.1 **平台配置同步器**：在 `nexum-runtime/src/**` 增加 Runtime Token/平台 scope 请求、active-config schema 校验、revision 快照、启动加载和有界刷新；只使用 `nexum-ai 1.4.0` 原生 `McpServerConfig`/`NexumMcpRuntime`/`McpRegistry`，不得实现第二套 MCP 协议；验证同步成功、revision 不变跳过重建、无效响应 fail-closed、平台不可用保留 last-known-good 和重启恢复。
- [x] 2.2 **连接生命周期与 Agent 工具目录**：实现 HTTP/SSE/Streamable HTTP 与 stdio 配置转换、全局 scope 注册、超时/有限退避/错误分类、单 MCP 隔离、禁用/替换优雅移除和 MCP tool catalog 到 Agent 的可见性；验证慢服务、认证失败、单服务故障、工具名冲突、停用移除和所有 Agent 共享已审核集合。

## 3. MCP 广场前端真实闭环

- [ ] 3.1 **API/store 与上传交互**：将 `McpMarketplacePage` 从 seed/假授权改为真实分页 API；增加 JSON/YAML 上传对话框，提供文件限制、校验、pending/loading、失败保留输入、重试和重复提交保护；更新 Mock handler、类型和 i18n；验证上传成功进入待审核、失败可重试、空态/权限拒绝/窄屏/键盘操作。
- [ ] 3.2 **审核与全局状态交互**：实现待审核/已审核/已停用状态、审核意见、启停、删除确认、Runtime degraded 提示和“全局可用”状态；成功响应按稳定 ID 增量 merge，不整页重载；验证审核通过自动展示全局可用、停用/删除状态恢复、慢网络不重复提交和辅助技术可感知的状态反馈。

## 4. 集成验证与交付审计

- [ ] 4.1 **跨模块闭环验证**：使用真实 Spring API、Runtime 和前端 transport 验证“上传 → 待审核 → 审核通过 → Runtime 同步 → Agent 工具可发现 → 停用移除”；验证 Runtime 不可用时平台保留可恢复状态且不误报成功，并补齐集成测试/验收脚本所需证据。
- [ ] 4.2 **全量质量与 workflow gates**：执行 `openspec validate mcp-global-integration --strict`、后端/前端/Runtime 全量测试、typecheck/build；完成 REST API documentation、backend reliability、frontend interaction、logging boundaries、code-review-spec、plan-implementation consistency、project-hygiene secret/artifact check 和 per-task/final audit，修复所有发现后再标记完成。

## Workflow follow-up

- 每个主任务按 RED → GREEN → broader verification → review → per-task audit → commit → merge 回 `develop` 的独立 task branch 执行。
- 全部任务完成并完成最终审计后，归档 `mcp-global-integration` OpenSpec change，并验证 `develop` 包含全部合并结果。
