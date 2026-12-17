# Design

## Context

See `proposal.md` for the user-facing problem. 当前所有 `/api/v1/**` 请求都经过集中式授权管理器；策略默认要求叶子菜单权限，`/platform/root-status` 目前错误地绑定到 `menu:settings`，而 `/platform/settings` 的读写接口仍应受平台设置权限保护。

## Goals / Non-Goals

**Goals:**

- 增加可表达“只要求已认证、不要求菜单权限”的受保护 API 策略。
- 让根目录状态接口对所有已认证用户可读，但不暴露物理根目录路径。
- 让平台设置接口继续只允许平台管理员访问。
- 用授权集成测试覆盖普通用户、管理员和匿名请求边界。

**Non-Goals:**

- 不改变根目录的创建、可写性校验或持久化逻辑。
- 不改变项目创建接口自身的项目菜单权限。
- 不开放匿名访问，不放宽未登记 API 的 fail-closed 行为。

## Decisions

### Decision 1: Add an explicit authenticated-only policy mode

在 `ApiAuthorizationPolicy` 中允许菜单权限集合为空，并由授权管理器将空菜单集合解释为“当前请求已认证即可”。注册表提供专用策略构造方法，避免用某个业务菜单伪装公共能力。

备选方案是把根目录状态绑定到 `menu:projects`，但这会让没有项目菜单的已登录用户无法读取公共平台健康信息，也不能准确表达权限语义；不采用。

### Decision 2: Keep platform settings protected independently

`GET/PUT /platform/settings` 继续分别要求平台设置菜单和管理员操作权限；只有 `GET /platform/root-status` 使用 authenticated-only 策略。状态响应不包含根目录路径，因此不会把平台设置内容泄露给普通用户。

### Decision 3: Preserve fail-closed behavior

空菜单只对显式登记的根目录状态路径生效。授权管理器仍拒绝未登记的 `/api/v1/**` 路径，超级管理员也不能绕过未知策略。

## Risks / Trade-offs

- [Risk] 任意已登录用户可以知道根目录是否可用。→ [Mitigation] 接口只返回健康状态，不返回物理路径、目录结构或权限细节；这是项目创建前置条件所需的公共能力。
- [Risk] 空菜单集合可能被误用于敏感接口。→ [Mitigation] 增加命名明确的 authenticated-only 构造方法、策略单测和普通用户访问平台设置的反向测试。

## Migration Plan

无需数据库迁移或数据修复。部署应用后，已有登录用户重新加载新建项目页面即可使用根目录状态检查；回滚只需恢复授权策略代码。

## Open Questions

无。
