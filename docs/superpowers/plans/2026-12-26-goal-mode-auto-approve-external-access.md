# Goal Mode Auto-Approve External Access Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make Goal Mode automatically allow permission requests, including workspace-external requests, while preserving explicit deny policies and ordinary-mode approval behavior.

**Architecture:** Add a small Runtime-level Permission Broker wrapper. It delegates immediately for non-goal Sessions, then evaluates the persisted policy for goal-mode Sessions, returns `deny` for explicit deny matches, and otherwise returns `allow`. Inject the wrapper through `createLocalRuntime` so the dependency package remains unchanged.

**Tech Stack:** Bun, TypeScript, `nexum-ai@1.2.0`, Bun test.

---

### Task 1: Add the goal-mode permission boundary

**Files:**
- Create: `nexum-runtime/src/goal-mode-permission-broker.ts`
- Modify: `nexum-runtime/src/runtime-factory.ts`
- Test: `nexum-runtime/test/goal-mode-permission-broker.test.ts`
- Update: `openspec/changes/goal-mode-auto-approve-external-access/tasks.md`

**Boundary and dispatch:**
- Module-oriented owner: Runtime permission boundary.
- Owned responsibility: permission effect selection and Runtime Broker injection.
- Allowed files: the three Runtime files above and the OpenSpec task marker.
- Out of scope: frontend UI, backend controllers, Nexum dependency contents, tool executors, and policy HTTP routes.
- Dependencies: existing `NexumPermissionBroker`, `NexumPermissionPolicyStore`, `SessionStore`, and `createLocalRuntime` options.
- Focused verification: `bun test test/goal-mode-permission-broker.test.ts`.
- Broader verification: `bun run typecheck` and `bun test src test`.
- Handoff evidence: focused RED/GREEN output, typecheck output, full Runtime test output, and diff review.
- Dispatch decision: execute directly because the task has one shared Runtime composition boundary and delegation would create overlapping edits.

- [ ] **Step 1: Write the failing test**

  Add a fake policy store, Session store, and fallback Broker. Assert that a goal-mode request with `requiresExplicitConsent: false` returns `allow`, a goal-mode request with `requiresExplicitConsent: true` returns `allow`, an explicit `deny` returns `deny`, and a non-goal request calls the fallback Broker. Also assert that a missing Session does not auto-allow.

- [ ] **Step 2: Run the focused test and verify RED**

  Run `bun test test/goal-mode-permission-broker.test.ts` from `nexum-runtime/`.

  Expected result: the test fails because `src/goal-mode-permission-broker.ts` does not exist or does not expose the expected wrapper behavior; no existing test failure should be used as the RED signal.

- [ ] **Step 3: Implement the minimal wrapper**

  Implement the equivalent of:

  ```ts
  const fallback = createNexumPermissionBroker({ policyStore, interactionStore })
  return {
    ...fallback,
    evaluate: async (request) => {
      const session = await sessionStore.get(request.sessionID)
      if (session?.goalMode !== true) return fallback.evaluate(request)
      const decision = evaluateNexumPermissionPolicy(request, await policyStore.list())
      if (decision.effect === 'deny') return 'deny'
      return 'allow'
    },
  }
  ```

  Inject the returned Broker into both `createLocalRuntime` calls in `createDeliveryRuntime`, using the already-created persistence stores. Keep the existing attachment policy initialization and model setup unchanged.

- [ ] **Step 4: Run focused verification and typecheck**

  Run `bun test test/goal-mode-permission-broker.test.ts` and `bun run typecheck`.

  Expected result: the focused tests pass and TypeScript reports no errors.

- [ ] **Step 5: Run broader verification and review the diff**

  Run `bun test src test`. Review `git diff --check`, confirm no dependency or public API files changed, and compare the implementation against the OpenSpec acceptance scenarios. Fix any findings before completing the task.

- [ ] **Step 6: Mark the OpenSpec task complete**

  Change the tracked task marker to `- [x] 1.1`/`1.2`/`1.3` only after their corresponding gates pass, then run `openspec validate goal-mode-auto-approve-external-access --strict`.
