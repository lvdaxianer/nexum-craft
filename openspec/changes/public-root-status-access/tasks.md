# Tasks

## 1. Authenticated platform health access

- [x] 1.1 **授权策略模块**：负责 `ApiAuthorizationPolicy`、`ApiAuthorizationManager`、`ApiAuthorizationPolicyRegistry` 及其安全测试；只允许修改上述授权模块和 `PermissionAuthorizationTest`、`ApiAuthorizationPolicyRegistryTest`，不修改平台设置服务、项目业务逻辑或前端；依赖现有 Bearer 认证和错误契约；先新增普通用户访问 `/api/v1/platform/root-status` 成功、普通用户访问 `/api/v1/platform/settings` 返回 `403`、匿名访问根状态返回 `401` 的失败测试，运行 `mvn -q -Dtest=PermissionAuthorizationTest,ApiAuthorizationPolicyRegistryTest test` 确认 RED，再实现 authenticated-only 策略并重复该命令确认 GREEN，最后运行 `mvn -q test` 作为 broader verification；交付证据包括 RED/GREEN 输出、完整测试输出、授权策略 diff 和代码审查结果。

## Workflow follow-up

- 任务通过计划一致性审计、backend reliability、code-review-spec 和 per-task audit 后标记完成。
- 使用项目提交规范创建一个包含 OpenSpec 追溯 footer 的原子提交，并合并回 `develop`。
- 完成最终审计后归档 `public-root-status-access`。
