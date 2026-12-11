# Nexum 会话闲置自动续期 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 Nexum 的 prompt、SSE、历史/状态和权限请求在短期 Access Token 过期后复用现有 Refresh Cookie 自动恢复，并继续当前会话。

**Architecture:** 在 `ApiClient` 暴露已有单飞刷新状态的安全入口；在 `createAuthenticatedFetch` 统一处理首次 401、调用刷新、注入新 Token 并最多重试一次。所有 Nexum client/adapter 已通过该 Fetch，因此无需分别修改 Session、Delivery 或 Chat Surface。

**Tech Stack:** Vue 3、TypeScript、Fetch API、Vitest、Vite。

---

### Task 1: Extend the shared platform client with a refresh entry point

**Files:**
- Modify: `frontend/src/api/client.ts:41-129`
- Test: `frontend/src/api/client.spec.ts`

- [ ] **Step 1: Write the failing test**

  Add a test that installs a refresh handler, invokes the public Nexum-facing refresh method twice before the handler resolves, and asserts the handler is called once and both callers receive the same new token.

- [ ] **Step 2: Run the focused test to verify it fails**

  Run: `npm run test:unit -- --run src/api/client.spec.ts`

  Expected: FAIL because the public refresh entry point does not exist.

- [ ] **Step 3: Implement the minimal entry point**

  Keep the existing private single-flight implementation and add one public method that returns `refreshAccessToken()` without exposing the handler or refresh promise. Do not change normal API retry behavior.

- [ ] **Step 4: Run the focused test to verify it passes**

  Run: `npm run test:unit -- --run src/api/client.spec.ts`

  Expected: PASS, including the existing 401 retry and concurrency tests.

### Task 2: Make every Nexum Fetch request recover once after an expired token

**Files:**
- Modify: `frontend/src/api/nexum-adapter.ts:1-30`
- Test: `frontend/src/api/nexum-adapter.spec.ts`

- [ ] **Step 1: Write the failing tests**

  Cover: a Nexum request returning 401 then 200 after refresh; concurrent 401 requests sharing one refresh; refresh failure returning the original 401 without a second request; and the retry carrying the rotated `Authorization` header.

- [ ] **Step 2: Run the focused tests to verify they fail**

  Run: `npm run test:unit -- --run src/api/nexum-adapter.spec.ts`

  Expected: FAIL because the current wrapper only attaches the original Access Token.

- [ ] **Step 3: Implement one-time retry at the shared boundary**

  Make `createAuthenticatedFetch` asynchronous. Preserve the existing request headers, attach the current token, return non-401 responses unchanged, and for a first 401 with a token call `apiClient.refreshForAuthenticatedRequest()`. On a token result, retry the original input once with the new header; otherwise return the first response. Clone replayable `Request` inputs before the first call so SSE/JSON requests retain their body and signal. Do not log tokens or response bodies.

- [ ] **Step 4: Run the focused tests to verify they pass**

  Run: `npm run test:unit -- --run src/api/client.spec.ts src/api/nexum-adapter.spec.ts`

  Expected: PASS, with exactly one refresh call for concurrent 401 responses.

### Task 3: Verify the complete frontend change

**Files:**
- Verify: `openspec/changes/auto-refresh-nexum-session/*`
- Verify: `docs/superpowers/specs/2026-12-12-nexum-session-auto-refresh-design.md`

- [ ] **Step 1: Run the full frontend unit suite**

  Run: `npm run test:unit -- --run`

  Expected: all existing and new tests pass.

- [ ] **Step 2: Run typecheck and production build**

  Run: `npm run typecheck && npm run build`

  Expected: TypeScript and Vite build complete successfully.

- [ ] **Step 3: Run OpenSpec and repository hygiene checks**

  Run: `openspec validate auto-refresh-nexum-session --strict`; inspect `git diff --check`, `git diff`, and `git ls-files` for secrets or build artifacts.

  Expected: strict validation passes; only the planned frontend, tests and design/spec artifacts are changed.

## Review checklist

- No new dependency or backend contract change.
- No refresh loop: each Nexum request retries at most once.
- Concurrent 401 responses use the existing single-flight refresh promise.
- Refresh failure preserves the original 401 and does not create a new Nexum Session.
- No Access Token, Refresh Token, Cookie or response body is logged.
- Existing SSE URL and permission policy behavior remain covered.
