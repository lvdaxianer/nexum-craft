# Tasks

## 1. UUIDv7 generator and entity boundary

- [ ] 1.1 Add failing tests for UUIDv7 version/variant bits, millisecond timestamp extraction, uniqueness, clock rollback, and same-millisecond monotonic ordering; verify the focused Maven test fails before implementation.
- [ ] 1.2 Implement the Java 21 UUIDv7 generator with a protected logical clock and 12-bit monotonic sequence; verify all generator tests pass without adding a UUID dependency.
- [ ] 1.3 Change `BasePlatformEntity` to assign a `UUID` before persistence and remove identity generation; verify a JPA entity receives a non-null UUIDv7 ID.

## 2. Backend resource identifier contract

- [ ] 2.1 Convert all generated entity IDs and internal FK fields from `Long` to `UUID`, while preserving numeric versions, sequences, counters, sizes and latency fields; verify `./mvnw -f backend/pom.xml -DskipTests compile` succeeds.
- [ ] 2.2 Convert repositories, services, security context, controllers, request records and response records to UUID parameters and remove numeric-only `@Positive` validation; verify no resource-ID `Long` remains outside numeric fields or tests.
- [ ] 2.3 Add/adjust backend API contract tests for UUID JSON strings, invalid numeric IDs, and valid UUID platform scoping; verify focused Spring tests pass.

## 3. Frontend UUID contract

- [ ] 3.1 Change frontend API and store resource identifiers to `string`, preserving numeric version/counter fields; verify TypeScript typecheck passes.
- [ ] 3.2 Update route builders, request payloads, equality checks and mock/API normalization to pass UUID strings without numeric conversion; verify frontend unit tests pass.

## 4. PostgreSQL/H2 data-preserving migration

- [ ] 4.1 Add a failing migration test with linked legacy bigint rows across organization, model, project, workspace, session binding and delivery tables; verify it fails before V21 exists.
- [ ] 4.2 Implement `V21__uuidv7_primary_keys` with explicit table/FK mappings, UUIDv7 backfill, orphan checks, temporary-column swaps, constraint/index recreation, and row/relation invariant checks; verify the migration test passes.
- [ ] 4.3 Extend migration assertions for PostgreSQL UUID column types, no identity sequence dependency, all FK targets, and Flyway idempotent history; verify H2 migration/JPA validation remains green.

## 5. Full verification and delivery

- [ ] 5.1 Run the complete backend suite and frontend typecheck/unit suite; verify all tests pass and Flyway reaches V21.
- [ ] 5.2 Back up the local `nexum_craft_backend` PostgreSQL database, apply V21 through the dev backend, and verify login, model list, project, workspace, session binding and delivery smoke flows with UUID routes.
- [ ] 5.3 Review `git diff develop...HEAD`, confirm unrelated main-worktree changes are untouched, run the task closeout audit, commit the final branch, and record exact verification evidence.

## Workflow follow-up

- Merge the task branch into `develop` only after review and verification gates pass.
- Push `develop` and the task branch according to repository delivery policy.
- Remove the task worktree and task branch only after direct-ancestor merge evidence and a final clean-state audit.
