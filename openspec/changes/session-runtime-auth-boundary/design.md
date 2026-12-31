# Design

## Context

参见 `proposal.md` 的问题说明。当前平台有两条不同的 Bearer 边界：浏览器到 Spring 的用户 Access Token，以及 Spring/Runtime 之间的服务令牌。现有会话 bridge 会透明转发 Runtime 的 401/403，前端因此无法区分两种鉴权失败；MCP active-config 则复用了用户认证过滤器，不能接受 Runtime 服务令牌。

## Goals / Non-Goals

**Goals:**

- 为 Runtime active-config 提供独立、内部、平台范围受控的服务鉴权。
- 让会话 bridge 的 Runtime 下游失败使用稳定的 `DELIVERY_NEXUM_UNAVAILABLE` 错误边界。
- 保持真正的平台用户认证失败仍按现有 Refresh/重新登录流程处理。
- 让缺失的 Runtime bridge token 在 Backend 启动阶段显式失败，并同步本地部署模板。

**Non-Goals:**

- 不改变 MCP 配置格式、审核状态机、版本修订机制或全局 Agent 可见性。
- 不改变用户 Access Token 的刷新策略、Cookie 生命周期或登录页面交互。
- 不把 Runtime 端口暴露给浏览器，也不在日志或响应中输出任何令牌。

## Decisions

1. **active-config 使用内部 Runtime 路由和服务令牌。**
   将 Runtime 请求从用户 API 路由迁移到 `/api/internal/nexum/mcps/active`，由 Controller/Service 使用 `nexum.bridge.token` 做常量时间校验，并要求 `X-Nexum-Platform-Id` 与平台配置一致。这样复用现有 `/api/internal/nexum/**` 不走用户 Bearer 过滤器的边界；不选择让 Runtime 伪造用户 Session，因为那会混淆主体、刷新语义和审计责任。

2. **桥接下游鉴权失败映射为上游不可用。**
   会话 bridge 继续在入口校验浏览器用户身份和会话归属；只有进入 Runtime 转发后收到的 401/403 才映射为稳定的 `DELIVERY_NEXUM_UNAVAILABLE`（HTTP 503），并丢弃下游响应体。这样前端不会把下游服务令牌问题当作用户登出，同时不放宽平台访问控制。

3. **Runtime token 配置 fail-fast。**
   Backend 的 `NEXUM_BRIDGE_TOKEN` 作为连接受保护 Runtime 的必需配置；应用启动时拒绝空值。`.env.example`、本地 Runtime 启动脚本和运维文档使用同一占位符契约，真实令牌只通过环境注入。测试通过显式测试配置或构造器参数提供令牌，不依赖共享环境。

4. **前端保持认证恢复边界不变。**
   前端继续只对平台 API 的 401 执行一次 Refresh；bridge 返回 503 时由会话页的现有错误/重试路径处理，不调用 `notifyAuthenticationLost`。不在前端根据响应文本猜测错误类型，平台和 Runtime 的区分由后端稳定状态码与错误码完成。

## Risks / Trade-offs

- [Runtime 与 Backend 的令牌不一致] → Backend 明确 fail-fast，Runtime active-config 和 bridge 测试覆盖 401/403，部署检查验证两端配置存在且一致。
- [下游 401 被统一为 503 后诊断信息减少] → 响应仅返回安全错误码和 traceId，后端保留脱敏的状态类别日志；不返回原始 Runtime 响应。
- [旧 Runtime 仍请求旧 active-config 路径] → 同一变更同步 Runtime 客户端与 API 文档，先更新平台和 Runtime 再重启；旧路径不作为浏览器可用入口保留。
- [配置变更导致本地服务无法启动] → `.env.example` 和启动说明提前声明必填项，测试环境提供专用非敏感占位配置。

## Migration Plan

1. 在测试和本地环境注入同一个非生产 Runtime token，先验证 Backend/Runtime 健康检查和 active-config 请求。
2. 发布 Backend 的内部 active-config 路由、下游错误映射和必填配置校验。
3. 发布 Runtime 的新 active-config 路径调用，重启 Runtime 触发 MCP 全局集合恢复。
4. 验证已登录用户进入会话不会因 Runtime 401 退出；再验证真正失效的用户 Access Token 仍进入登录恢复流程。
5. 回滚时同时回滚 Backend 与 Runtime 版本；若仅回滚 Runtime，active-config 可能不可用，但不会绕过用户认证或暴露 Runtime 端口。
