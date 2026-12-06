# UUIDv7 Primary Keys Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 Nexum Craft 的所有生成型业务主键和内部外键迁移为 PostgreSQL `uuid` / Java `UUID`，由应用生成可按时间排序的 UUIDv7，同时保留已有数据和关系。

**Architecture:** 公共 JPA 基类使用应用侧 UUIDv7 生成器，领域实体和内部引用统一使用 `UUID`；版本号、序列、计数器和外部字符串保持原类型。Flyway V21 使用 Java migration 为每个旧 bigint ID 建立 UUID 映射，转换所有内部外键并重建约束/索引；HTTP JSON 由 Java UUID 序列化为字符串，前端统一按 `string` 使用。

**Tech Stack:** Java 21, Spring Boot 3.5, Hibernate/JPA, Flyway 11, PostgreSQL, H2 PostgreSQL mode, Vue 3, TypeScript, Maven.

---

### Task 1: Lock the UUIDv7 contract with failing tests

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/common/persistence/UuidV7GeneratorTest.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/common/persistence/BasePlatformEntityUuidTest.java`
- Create: `backend/src/test/java/com/nexumcraft/platform/common/web/UuidIdentifierContractTest.java`

- [ ] **Step 1: Write the failing UUIDv7 tests**

  Assert that generated values have version 7, RFC 9562 variant, nondecreasing millisecond timestamps, uniqueness under same-millisecond generation, and monotonic order after clock rollback. Use a fixed/test clock seam so the assertions do not depend on wall-clock scheduling.

- [ ] **Step 2: Run the focused tests and verify RED**

  Run: `./mvnw -f backend/pom.xml -Dtest=UuidV7GeneratorTest,BasePlatformEntityUuidTest,UuidIdentifierContractTest test`

  Expected: FAIL because the generator and UUID entity contract do not exist yet.

- [ ] **Step 3: Commit the RED tests**

  Run: `git add backend/src/test && git commit -m "test: define uuidv7 identifier contract"`

### Task 2: Implement UUIDv7 generation and JPA ID assignment

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/common/persistence/UuidV7Generator.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/common/persistence/BasePlatformEntity.java`
- Modify: `backend/pom.xml` only if compilation requires no external dependency (do not add a UUID library)
- Test: `backend/src/test/java/com/nexumcraft/platform/common/persistence/UuidV7GeneratorTest.java`

- [ ] **Step 1: Implement the minimal UUIDv7 generator**

  Use 48-bit Unix milliseconds, a synchronized/atomic 12-bit same-millisecond sequence, version nibble `0111`, RFC variant `10`, and a random 62-bit tail. Clamp timestamps forward when the system clock moves backward; advance the logical millisecond after the sequence space is exhausted.

- [ ] **Step 2: Assign IDs before JPA insert**

  Change `BasePlatformEntity.id` from `Long` to `UUID`, remove `GenerationType.IDENTITY`, and in `@PrePersist` assign `UuidV7Generator.next()` only when the ID is null. Keep platform and audit timestamps unchanged.

- [ ] **Step 3: Run focused tests and verify GREEN**

  Run: `./mvnw -f backend/pom.xml -Dtest=UuidV7GeneratorTest,BasePlatformEntityUuidTest test`

  Expected: PASS with UUID version and monotonicity assertions.

- [ ] **Step 4: Commit the generator boundary**

  Run: `git add backend/src/main/java backend/src/test/java && git commit -m "feat: generate uuidv7 entity identifiers"`

### Task 3: Convert domain entities, repositories, services, and Java API contracts

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/domain/AuditLog.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/domain/PlatformUser.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/domain/RefreshTokenRecord.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/domain/UserSession.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/repository/PlatformUserRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/repository/UserSessionRepository.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/security/AuthenticatedUser.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/auth/web/UserSummary.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/domain/Department.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/domain/UserRole.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/organization/domain/RolePermission.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectConfiguration.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectProvisioning.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/domain/SessionBinding.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/domain/WorkspaceConfiguration.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/domain/WorkspaceSnapshot.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/domain/WorkspaceTask.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/model/domain/ModelConfiguration.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/domain/SkillResource.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/domain/SkillResourceVersion.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/delivery/domain/DeliveryArtifact.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/delivery/domain/DeliveryExecution.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/delivery/domain/DeliveryIdempotencyRecord.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/delivery/domain/DeliveryRound.java`
- Modify: all repository/service/controller/DTO files returned by `rg -l '\bLong\b' backend/src/main/java/com/nexumcraft/platform`

- [ ] **Step 1: Replace only resource IDs and internal FKs**

  Convert entity `id`, fields ending in `Id`, repository ID parameters, service/controller resource ID parameters and response/request resource IDs to `UUID`. Leave `version`, `lockVersion`, `artifactVersion`, `tokenVersion`, `lastEventSequence`, model probe latency, file sizes and other numeric counters as `Long`/`long`.

- [ ] **Step 2: Replace numeric validation and imports**

  Remove `@Positive` from UUID path/query/body fields, use `UUID` binding for controller parameters, import `java.util.UUID`, and keep `@NotNull`/`@NotBlank` constraints where they still apply.

- [ ] **Step 3: Update query projections and security context**

  Change JPQL/native projection return types, `AuthenticatedUser.id`, audit target arguments, and repository collection parameters from `Long` to `UUID`; retain `target_id` and external Nexum IDs as strings.

- [ ] **Step 4: Run compilation and focused backend tests**

  Run: `./mvnw -f backend/pom.xml -DskipTests compile`

  Expected: compilation succeeds with no remaining resource-ID `Long` references; remaining `Long` references are numeric counters or unrelated values.

- [ ] **Step 5: Commit the Java type migration**

  Run: `git add backend/src/main/java && git commit -m "refactor: use uuid resource identifiers"`

### Task 4: Convert frontend API types and UUID route handling

**Files:**
- Modify: `frontend/src/modules/auth/api.ts`
- Modify: `frontend/src/modules/organization/api.ts`
- Modify: `frontend/src/modules/project/api.ts`
- Modify: `frontend/src/modules/workspace/api.ts`
- Modify: `frontend/src/modules/marketplace/api.ts`
- Modify: `frontend/src/api/pagination.ts`
- Modify: relevant module stores/pages that still parse resource IDs as numbers
- Test: existing `frontend/src/**/*.spec.ts` API contract tests and `frontend/tests/e2e`

- [ ] **Step 1: Change backend ID shapes to string**

  Type resource IDs and internal references as `string`; normalize API response IDs with `String(...)` only at the boundary and remove numeric comparisons/positive-number assumptions.

- [ ] **Step 2: Update request builders and routes**

  Pass UUID strings unchanged in path segments and request payloads; do not call `Number(id)` or use numeric-only validation for projects, workspaces, models, organization resources, deliveries, tasks or snapshots.

- [ ] **Step 3: Run frontend typecheck and tests**

  Run: `npm --prefix frontend run typecheck && npm --prefix frontend run test -- --run`

  Expected: typecheck and existing API/store tests pass.

- [ ] **Step 4: Commit the frontend contract migration**

  Run: `git add frontend && git commit -m "refactor: handle resource ids as uuid strings"`

### Task 5: Add the data-preserving Flyway UUID migration

**Files:**
- Create: `backend/src/main/java/db/migration/V21__uuidv7_primary_keys.java`
- Create: `backend/src/test/java/com/nexumcraft/platform/common/migration/UuidPrimaryKeyMigrationTest.java`
- Modify: `backend/src/test/java/com/nexumcraft/platform/common/migration/FlywayMigrationVersionTest.java` if the expected latest version is asserted

- [ ] **Step 1: Write the migration RED test**

  Build a representative legacy schema with bigint IDs for departments, users, models, projects, workspaces, session bindings and delivery rows; insert linked records; execute the migration; assert all row counts, UUID primary keys, UUID foreign keys and cross-table relationships. Add a test that orphan references fail before constraints are added.

- [ ] **Step 2: Run the migration test and verify RED**

  Run: `./mvnw -f backend/pom.xml -Dtest=UuidPrimaryKeyMigrationTest test`

  Expected: FAIL because V21 is absent.

- [ ] **Step 3: Implement the table mapping and UUID backfill**

  Define an explicit ordered table list and FK map in the migration. Read old bigint IDs, generate one UUIDv7 per row, add temporary UUID columns, backfill direct and nullable FKs from the in-memory maps, and assert no non-null source reference lacks a target mapping.

- [ ] **Step 4: Swap columns and rebuild constraints/indexes**

  Drop only constraints that depend on converted columns, swap temporary columns into the original names, recreate primary keys, all internal foreign keys, unique constraints and indexes from V1-V20, and add missing project/workspace/model FKs for session binding/provisioning after orphan checks.

- [ ] **Step 5: Verify row and relation invariants in the migration**

  Check counts before/after, no duplicate/null primary keys, no orphan FKs, and UUID SQL types before returning. Keep the whole conversion transactional and never delete a table.

- [ ] **Step 6: Run migration tests and verify GREEN**

  Run: `./mvnw -f backend/pom.xml -Dtest=UuidPrimaryKeyMigrationTest test`

  Expected: PASS for data preservation, UUID types, constraints and failure on orphan data.

- [ ] **Step 7: Commit the migration**

  Run: `git add backend/src/main/java/db/migration backend/src/test/java/com/nexumcraft/platform/common/migration && git commit -m "feat: migrate business keys to uuidv7"`

### Task 6: Verify full application behavior and local PostgreSQL migration

**Files:**
- Modify only if verification exposes a defect: corresponding backend/frontend files
- Create outside the repository: a PostgreSQL dump under a temporary directory, never committed

- [ ] **Step 1: Run the complete backend verification**

  Run: `./mvnw -f backend/pom.xml test`

  Expected: all backend tests pass, Flyway reaches V21, and JPA validation succeeds.

- [ ] **Step 2: Run the complete frontend verification**

  Run: `npm --prefix frontend run typecheck && npm --prefix frontend run test -- --run`

  Expected: typecheck and unit tests pass.

- [ ] **Step 3: Back up and inspect the local PostgreSQL database**

  Run: `pg_dump --format=custom --file=<temporary-backup-path> --dbname=postgresql://nexum_craft:local-dev-password@localhost:5432/nexum_craft_backend`

  Expected: backup succeeds before any schema conversion; do not run V21 against a database whose backup failed.

- [ ] **Step 4: Apply V21 to the local database and verify smoke flows**

  Start the backend with the existing dev PostgreSQL environment, then verify Flyway/JPA startup, login, model listing, project creation, workspace creation, session binding and delivery lookup using UUID route values.

- [ ] **Step 5: Request code review and audit the task**

  Run the repository review checklist, inspect `git diff develop...HEAD`, verify the main worktree’s unrelated changes are untouched, and run the task closeout audit before merge.

- [ ] **Step 6: Commit any verification-only fix and report evidence**

  Run: `git status --short`, `git log --oneline --decorate -5`, and record exact test/DB verification results in the final handoff.

