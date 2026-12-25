# Design

## Context

见 `proposal.md`。当前 `nexum-ai@1.1.2` 的 ChatSurface 已实现模型池加载和 Session 模型绑定更新。前端 adapter 会先请求 `/api/nexum/providers`，必要时回退到 `/api/experimental/nexum/models`；选择模型后使用 `/api/nexum/session/{sessionID}/models`。三个平台 bridge 目前只允许旧的 `/api/nexum/model` 读取路径，因此模型池加载失败并隐藏选择器。

## Goals / Non-Goals

**Goals:**

- 让工作区、快速会话和交付会话都能使用依赖已提供的多模型选择 UI。
- 仅放行模型目录的明确只读路径，并复用现有会话归属、认证和 Runtime token 机制。
- 保证模型绑定更新只能作用于当前已授权 Runtime Session。
- 用 bridge 服务测试覆盖成功转发和非法路径拒绝。

**Non-Goals:**

- 不升级 `nexum-ai`，不复制或重写 ChatSurface UI。
- 不新增平台模型管理 API、数据库字段或模型 fallback 策略。
- 不放宽任意 Runtime 管理路径，不改变现有权限策略和事件流行为。

## Decisions

### 1. 在三个 bridge 中增加相同的最小只读白名单

为工作区、快速会话和交付 bridge 统一允许 `GET /api/nexum/providers` 与 `GET /api/experimental/nexum/models`。前者是 ChatSurface 的首选模型池目录，后者是旧/兼容 Runtime 的模型列表回退。继续保留 `/api/nexum/model`，以兼容已有单模型读取。

替代方案：放开 `/api/nexum/**` 或把目录转发改成新的平台 API。前者会扩大 Runtime 暴露面，后者会重复实现依赖已有协议的 UI 数据适配，均不符合当前边界。

### 2. 不新增模型更新代理逻辑

现有会话路径正则已经允许 `/api/nexum/session/{绑定 Runtime Session ID}/...`，因此 `PATCH /api/nexum/session/{id}/models` 会自动复用当前的会话归属校验。只补充回归测试，避免为已存在的安全边界引入第二套路径判断。

替代方案：单独添加 `/models/switch` 平台接口。这样会导致 ChatSurface adapter 不能直接复用 Nexum Session 协议，也增加契约和错误映射范围。

### 3. 目录请求限定 GET，写请求仍由会话路径规则控制

模型目录只允许 GET；任何其他方法或未列入白名单的路径继续走原有拒绝流程。模型绑定更新仍需要匹配当前 Runtime Session ID，并通过已有平台认证入口转发 Runtime token。

## Risks / Trade-offs

- [Risk] 旧 Runtime 不支持 `/api/nexum/providers` → [Mitigation] 保留并放行 `/api/experimental/nexum/models` 回退路径，ChatSurface 会按依赖逻辑尝试兼容目录。
- [Risk] 三个 bridge 的白名单未来再次漂移 → [Mitigation] 为每个 bridge 增加相同契约测试，并将路径作为 OpenSpec 行为要求保留。
- [Risk] Runtime 返回空模型池 → [Mitigation] 继续由 ChatSurface 展示未配置模型状态；本变更不伪造模型数据或绕过平台模型配置。

## Migration Plan

1. 在 bridge 单元测试中先验证新增模型目录请求当前被拒绝。
2. 增加最小白名单实现，使回归测试通过。
3. 运行后端 bridge 测试、前端 ChatSurface/adapter 测试和完整构建。
4. 若 Runtime 兼容性异常，回滚 bridge 白名单提交即可，不涉及数据库迁移。
