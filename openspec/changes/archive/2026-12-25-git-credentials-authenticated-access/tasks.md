# Tasks

## 1. 个人凭据授权放开

- [x] 1.1 在集中式 API 授权策略中将 `/api/v1/account/git-credentials/**` 注册为仅要求登录身份的个人接口，并补充普通用户无菜单权限可访问、未登录仍被拒绝以及跨用户资源隔离的安全回归测试；验证命令：`mvn -q -Dstyle.color=never -Dtest=ApiAuthorizationPolicyRegistryTest,PermissionAuthorizationTest,GitCredentialControllerTest,GitCredentialServiceTest test`
- [x] 1.2 更新 `apis/git-credentials.md`，明确接口不需要菜单或组织权限、资源只属于当前用户，并完成 REST API 文档覆盖检查；验证命令：逐项核对 Controller 五个端点与模块文档、运行 `git diff --check`

## Workflow follow-up

- 完成 OpenSpec 验证、实现审查、后端可靠性与代码审查门禁后归档本 change。
