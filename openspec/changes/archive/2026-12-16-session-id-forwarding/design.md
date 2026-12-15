# Design

## Context

参见 `proposal.md`。当前快速会话 REST 资源使用平台会话 UUID，而 Nexum Runtime 使用独立的 Runtime Session ID；前端为了保持平台资源边界，使用平台 UUID 作为桥接入口和内部 Chat Protocol 的 sessionID，现有桥接层只允许 Runtime ID，造成活动会话的 prompt、历史和事件请求被误拒绝。

## Goals / Non-Goals

**Goals:**

- 在服务端桥接层完成平台会话 ID 到 Runtime Session ID 的受控解析与转发。
- 覆盖路径中的 session ID，以及权限策略 query 中的 `sessionID`。
- 保持当前用户归属校验、归档写保护和 Runtime ID 白名单，防止跨会话转发。

**Non-Goals:**

- 不改变快速会话 REST 响应结构。
- 不把 Runtime ID 暴露给前端。
- 不修改 Runtime 协议、模型配置或项目会话桥接逻辑。

## Decisions

1. **在快速会话桥接层转换标识。**
   - 通过外层 path 的平台会话 ID加载实体后，同时接受内部 path 中的当前平台 ID或当前 Runtime ID；转发前统一重写为 Runtime ID。
   - 选择该方案而不是向前端暴露 Runtime ID，因为平台 ID仍应是页面和资源边界的唯一标识，且不扩大接口契约。

2. **权限策略单独重写查询参数。**
   - `sessionID` query 若为当前平台 ID则转换为 Runtime ID；若已是 Runtime ID则原样保留；其他值拒绝。
   - 采用受控 query 重建，不直接拼接未经验证的标识。

3. **保留原有错误边界。**
   - 非当前会话标识继续映射为 `DELIVERY_INVALID_STATE`，不泄露 Runtime 资源是否存在。
   - 归档会话仍拒绝非 GET/HEAD 请求。

## Risks / Trade-offs

- [Risk] Runtime 路径或权限 query 的重写遗漏会导致部分 Chat Surface 能力仍不可用 → 对 prompt、messages、events、permission policy 分别增加桥接测试。
- [Risk] 重写逻辑放宽白名单导致跨会话访问 → 只接受当前平台 ID或当前 Runtime ID，并保留当前用户实体查询。
- [Risk] 旧项目会话桥接行为被误改 → 仅修改 `ConversationSessionNexumBridgeService`，不触碰 `SessionNexumBridgeService`。

## Migration Plan

1. 部署后端桥接修复；无需数据库迁移或前端数据迁移。
2. 通过会话桥接单测和后端全量测试验证。
3. 若需要回滚，回滚该服务提交即可，现有会话元数据与 Runtime Session 不受影响。
