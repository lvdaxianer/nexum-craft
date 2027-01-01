# Running Session Delete Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 删除归档会话时先停止 Runtime 活动执行，再可靠清理 Runtime、工作区和平台记录。

**Architecture:** 在现有服务端 Runtime 网关增加显式 cancel 操作；会话 Runtime provisioner 以 cancel → delete → local cleanup 的顺序编排外部调用，并沿用现有逐项批量失败与重试语义。前端只扩展单个/批量删除确认说明，保持现有请求和列表状态模型。

**Tech Stack:** Java 21、Spring Boot、JUnit 5、Mockito、Java HttpClient、Vue 3、TypeScript、Vitest、Element Plus。

---

### Task 1: Runtime 取消网关

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/NexumSessionGateway.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/HttpNexumSessionGateway.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/UnavailableNexumSessionGateway.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/session/service/HttpNexumSessionGatewayTest.java`

- [ ] Write a failing gateway test for POST cancel, 404 idempotency, and non-2xx stable error mapping.
- [ ] Run `./gradlew :backend:test --tests '*HttpNexumSessionGatewayTest'` and observe the new test fail because cancel is not implemented.
- [ ] Add the cancel method and minimal HTTP implementation with existing auth, timeout, URL encoding, and redacted logging conventions.
- [ ] Re-run the focused test and verify it passes.

### Task 2: Cleanup orchestration

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/DefaultConversationSessionRuntimeProvisioner.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/session/service/DefaultConversationSessionRuntimeProvisionerTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/session/service/ConversationSessionServiceTest.java`

- [ ] Write a failing provisioner test asserting cancel precedes delete and cancel failure prevents delete.
- [ ] Run `./gradlew :backend:test --tests '*DefaultConversationSessionRuntimeProvisionerTest'` and observe the new test fail.
- [ ] Implement the smallest sequential cleanup change and retain controlled local cleanup/error propagation.
- [ ] Re-run provisioner and service focused tests and verify batch failures remain retryable.

### Task 3: Confirmation copy

**Files:**
- Modify: `frontend/src/i18n/zh.ts`
- Modify: `frontend/src/i18n/en.ts`
- Test: `frontend/src/modules/session/components/SessionListPane.spec.ts`

- [ ] Add confirmation-body assertions for single and batch delete, then run the focused Vitest file and observe the new assertion fail.
- [ ] Update both locale strings to mention that running background tasks are stopped.
- [ ] Re-run the focused Vitest file and `bun run typecheck` from `frontend/` and verify both pass.

### Task 4: Verification and handoff

**Files:**
- Verify: all files above plus OpenSpec artifacts

- [ ] Run backend session tests, frontend session tests, OpenSpec validation, and the project build command.
- [ ] Review the diff against the approved proposal/design, then commit with the required Chinese Conventional Commit body/footer.
