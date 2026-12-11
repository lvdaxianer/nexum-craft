# Nexum SSE Checkpoint Concurrency Fix Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Prevent concurrent Nexum SSE reconnects from losing the monotonic event checkpoint or turning a committed `text/event-stream` response into a JSON error response.

**Architecture:** Replace the `SessionBinding` read-modify-save checkpoint path with a platform/workspace-scoped conditional SQL update that advances the sequence and version atomically. Treat checkpoint persistence as recoverable side state after an SSE response is committed, while preserving the existing unavailable error contract for failures before response commitment.

**Tech Stack:** Java 21, Spring Boot, Spring Data JPA, Flyway/PostgreSQL-compatible SQL, JUnit 5, AssertJ, Mockito, `HttpServer`, `MockHttpServletResponse`, Maven.

---

### Task 1: Establish the atomic checkpoint persistence contract

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/repository/SessionBindingRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/SessionBindingService.java`
- Create: `backend/src/test/java/com/nexumcraft/platform/session/repository/SessionBindingRepositoryTest.java`
- Create: `backend/src/test/java/com/nexumcraft/platform/session/service/SessionBindingServiceTest.java`

- [ ] **Step 1: Write the failing repository persistence test**

Create a `@DataJpaTest` using `@ActiveProfiles("test")`, `JdbcTemplate`, and the repository. Insert the minimum model, project, workspace, and active binding rows with UUID identifiers in `@BeforeEach`; then exercise the new repository operation with sequences `7`, `3`, and `11`. Assert that the stored binding has `lastEventSequence == 11`, that the duplicate/lower update returns zero, and that the successful updates increment the database `version` rather than using a stale managed entity. Add a concurrent test that starts two independent transactions with a `CountDownLatch`, submits sequences `17` and `19`, waits for both commits, and asserts the final sequence is `19` with no optimistic-lock exception.

Run from `backend/`:

```bash
mvn -q -Dtest=SessionBindingRepositoryTest test
```

Expected result before implementation: compilation fails because the repository method used by the test does not exist.

- [ ] **Step 2: Verify RED is caused by the missing atomic operation**

Confirm the failure names the absent repository operation or its contract, not a fixture or database migration error. If the test cannot start because of fixture setup, correct only the fixture until the test reaches the intended missing-method failure.

- [ ] **Step 3: Write the failing service delegation test**

Create a Mockito unit test that constructs `SessionBindingService` with mocked collaborators, stubs `WorkspaceAccessPolicy.requireActiveWorkspace`, calls `recordEventSequence(actor, workspaceId, 19L)`, and verifies `SessionBindingRepository.advanceEventSequence(actor.platformId(), workspaceId, 19L)` was called once. Verify that `findByPlatformIdAndWorkspaceId` and `save` are never called, proving the service no longer performs a JPA read-modify-save cycle.

Run:

```bash
mvn -q -Dtest=SessionBindingServiceTest test
```

Expected result before implementation: compilation fails because the repository method used by the test does not exist.

- [ ] **Step 4: Implement the minimal atomic repository and service path**

Add this repository contract:

```java
@Modifying
@Query(value = """
        UPDATE nexum_session_bindings
           SET last_event_sequence = :sequence,
               version = version + 1,
               updated_at = CURRENT_TIMESTAMP
         WHERE platform_id = :platformId
           AND workspace_id = :workspaceId
           AND status = 'ACTIVE'
           AND last_event_sequence < :sequence
        """, nativeQuery = true)
int advanceEventSequence(String platformId, UUID workspaceId, long sequence);
```

Keep `SessionBindingService.recordEventSequence` transactional and workspace-authorized, then delegate directly to the atomic repository method. Do not load or save a `SessionBinding` entity in this method. The conditional update must make duplicate and lower sequences no-ops and must update the JPA version column whenever the checkpoint advances.

- [ ] **Step 5: Run the persistence and service tests to verify GREEN**

Run:

```bash
mvn -q -Dtest=SessionBindingRepositoryTest,SessionBindingServiceTest test
```

Expected result: all checkpoint monotonicity, concurrent update, and delegation tests pass without `ObjectOptimisticLockingFailureException`.

- [ ] **Step 6: Refactor only after GREEN**

Remove fixture duplication with private test helpers if useful, keep SQL column names aligned with `V17__project_provisioning_and_session_binding.sql`, and rerun the same focused tests. Do not change the entity mapping or add a migration because the required columns already exist.

### Task 2: Keep committed SSE streams healthy when checkpoint persistence fails

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/SessionNexumBridgeService.java`
- Modify: `backend/src/test/java/com/nexumcraft/platform/session/service/SessionNexumBridgeServiceTest.java`

- [ ] **Step 1: Write the failing committed-stream test**

Extend `SessionNexumBridgeServiceTest` with an SSE runtime response containing one JSON `data:` event with sequence `7`. Make the mocked `SessionBindingService.recordEventSequence` throw `new DataIntegrityViolationException("checkpoint write failed")` after the response has been flushed. Call `bridge.proxy(...)` with an `Accept: text/event-stream` request and assert that the call returns normally, the response status remains `200`, and the response body still contains the sequence event. Verify the checkpoint method was attempted once.

Run:

```bash
mvn -q -Dtest=SessionNexumBridgeServiceTest#forwardsSseWhenCheckpointPersistenceFailsAfterCommit test
```

Expected result before implementation: FAIL with the data-access exception escaping from `collectSequence`.

- [ ] **Step 2: Implement the minimal SSE error boundary**

In `collectSequence`, catch `DataAccessException` around the checkpoint call, log one bounded `WARN` with only safe context (`workspaceId` and sequence) and the exception stack, then continue forwarding the stream. Do not log the Runtime bearer token or session ID. Preserve the existing `IOException` handling for malformed event JSON.

In `proxy`, when an `IOException` occurs after `response.flushBuffer()`, return without invoking the normal JSON error path if `response.isCommitted()` is true. Keep the existing `DELIVERY_NEXUM_UNAVAILABLE` exception when the response is not committed.

- [ ] **Step 3: Run the bridge tests to verify GREEN**

Run:

```bash
mvn -q -Dtest=SessionNexumBridgeServiceTest test
```

Expected result: the new committed-stream test and existing path/forwarding tests pass, and no `HttpMessageNotWritableException` is produced by the test.

- [ ] **Step 4: Refactor only after GREEN**

Keep the log at `WARN` because the checkpoint write is an abnormal but recoverable dependency failure; keep it out of the per-event success path. Re-run the bridge tests after any cleanup.

### Task 3: Review and verify the complete change

**Files:**
- Review: all files changed by Tasks 1–2, `openspec/changes/nexum-sse-checkpoint-concurrency/`, and this plan

- [ ] **Step 1: Run focused verification**

From `backend/`, run:

```bash
mvn -q -Dtest=SessionBindingRepositoryTest,SessionBindingServiceTest,SessionNexumBridgeServiceTest test
```

Expected result: PASS with no new warnings or error traces.

- [ ] **Step 2: Run broader verification**

Run:

```bash
mvn -q test
```

Then run the existing frontend checks without changing frontend dependencies:

```bash
cd ../frontend
npm run test:unit
npm run build
```

If the frontend has no `test` script, record that fact and run the available build/typecheck script instead.

- [ ] **Step 3: Perform code and artifact review**

Review the diff against `code-review-spec`, the backend reliability checklist, `logging-boundaries`, and the modified OpenSpec requirement. Confirm there is no frontend protocol change, no Runtime version change, no plaintext token/session ID in logs, no unbounded retry loop, and no new schema migration. Run:

```bash
openspec validate nexum-sse-checkpoint-concurrency --strict
git diff --check
git diff --stat
```

- [ ] **Step 4: Run local integration evidence when services are available**

Check the active Spring/Runtime pair with the existing safe health and SSE smoke procedure. Reconnect the same workspace stream, then inspect only the relevant log window for absence of `ObjectOptimisticLockingFailureException` and `No converter ... text/event-stream`. Record unavailable services as an evidence gap rather than claiming a smoke test passed.

- [ ] **Step 5: Commit the verified change**

After all tests, review, and OpenSpec validation pass, commit from the task worktree:

```bash
git add backend/src/main/java/com/nexumcraft/platform/session/repository/SessionBindingRepository.java \
  backend/src/main/java/com/nexumcraft/platform/session/service/SessionBindingService.java \
  backend/src/main/java/com/nexumcraft/platform/session/service/SessionNexumBridgeService.java \
  backend/src/test/java/com/nexumcraft/platform/session/repository/SessionBindingRepositoryTest.java \
  backend/src/test/java/com/nexumcraft/platform/session/service/SessionBindingServiceTest.java \
  backend/src/test/java/com/nexumcraft/platform/session/service/SessionNexumBridgeServiceTest.java \
  docs/superpowers/specs/2026-12-11-nexum-sse-checkpoint-design.md \
  docs/superpowers/plans/2026-12-11-nexum-sse-checkpoint-concurrency.md \
  openspec/changes/nexum-sse-checkpoint-concurrency
git commit -m "fix(session): stabilize Nexum SSE checkpointing"
```

- [ ] **Step 6: Merge only after closure gates pass**

Confirm the worktree is clean, branch name is under `fixes/`, `.source_branch` says `develop`, the task checklist is complete, and the worktree diff is reviewed. Merge the verified branch into `develop`, run the final verification/audit on `develop`, archive the OpenSpec change, and report the exact commit and test evidence.
