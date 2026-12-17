# Public Root Status Access Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让所有已认证用户读取非敏感的平台根目录健康状态，同时保持平台设置仅管理员可见和可改。

**Architecture:** 在集中式 API 授权策略中增加显式 authenticated-only 模式。只将 `GET /api/v1/platform/root-status` 切换到该模式；平台设置策略、未知 API 和项目业务授权保持原样。

**Tech Stack:** Java 21、Spring Boot、Spring Security、JUnit 5、MockMvc、Maven、OpenSpec。

---

## 文件边界

- 修改 `backend/src/main/java/com/nexumcraft/platform/auth/security/ApiAuthorizationPolicy.java`：允许无菜单策略表达已认证访问。
- 修改 `backend/src/main/java/com/nexumcraft/platform/auth/security/ApiAuthorizationManager.java`：执行已认证-only 策略。
- 修改 `backend/src/main/java/com/nexumcraft/platform/auth/security/ApiAuthorizationPolicyRegistry.java`：只为根目录状态注册已认证-only 策略。
- 修改 `backend/src/test/java/com/nexumcraft/platform/auth/security/PermissionAuthorizationTest.java`：覆盖普通、管理员和匿名边界。
- 修改 `backend/src/test/java/com/nexumcraft/platform/auth/security/ApiAuthorizationPolicyRegistryTest.java`：覆盖策略类型。

## Task 1: 根目录状态授权边界

直接执行回退理由：这是一个单任务的小范围安全修复，生产策略和集成测试共享同一个授权模块；委派会产生重叠写入和额外合并风险。

- [x] **Step 1: 写 RED 测试**：在 `PermissionAuthorizationTest` 增加普通用户访问 `/api/v1/platform/root-status` 返回 200、普通用户访问 `/api/v1/platform/settings` 返回 403、匿名访问 `/api/v1/platform/root-status` 返回 401；在 `ApiAuthorizationPolicyRegistryTest` 断言根状态策略菜单集合为空。
- [x] **Step 2: 运行 RED**：执行 `mvn -q -Dtest=PermissionAuthorizationTest,ApiAuthorizationPolicyRegistryTest test`，预期新增的普通用户根状态测试因当前策略要求 `menu:settings` 而失败，失败原因必须是授权状态而不是测试编译错误。
- [x] **Step 3: 实现 GREEN**：在授权策略模型中保留空菜单集合作为已认证-only 标记；授权管理器在认证已通过且策略菜单集合为空时放行；注册表仅将 `/api/v1/platform/root-status` 改为 authenticated-only 策略，不改变 `/platform/settings` 或未知 API 规则。
- [x] **Step 4: 运行 GREEN**：重复 `mvn -q -Dtest=PermissionAuthorizationTest,ApiAuthorizationPolicyRegistryTest test`，确认新增边界和既有授权测试全部通过。
- [x] **Step 5: broader verification**：执行 `mvn -q test`，确认后端全套测试通过；执行 `openspec validate public-root-status-access --strict`，确认 OpenSpec 计划有效。
- [x] **Step 6: review and audit**：按 backend-reliability 的 API contract、authentication/authorization、security、testing 维度和 code-review-spec 全量检查 diff；修复发现的问题后重复 focused/broader 验证，并记录审查结果。
- [x] **Step 7: commit**：运行 `git ls-files | grep -E '\.env|\.pem$|\.key$|credentials'` 完成 project-hygiene secret check，确认无工具目录、构建产物或密钥进入提交，然后按项目提交规范创建带 body/footer 的中文 Conventional Commit。
