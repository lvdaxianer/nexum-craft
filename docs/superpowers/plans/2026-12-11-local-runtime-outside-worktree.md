# 本地运行时目录迁移 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让开发和 POC 的本地运行数据稳定存放在项目根目录 `runtime/`，并确保这些数据不会进入 Git 或随任务 worktree 清理而丢失。

**Architecture:** 引入 `NEXUM_RUNTIME_ROOT` 作为本地运行时根目录，Maven 启动时默认使用 `${user.dir}/../runtime`，dev、poc 和公共日志配置通过它派生默认子目录；专用存储环境变量优先级更高，test 和 prod 的隔离/显式配置保持不变。仓库根 `.gitignore` 忽略整个 `runtime/`，worktree 启动必须显式指向主项目运行时目录。

**Tech Stack:** Spring Boot YAML profiles, Maven/JUnit 5, PostgreSQL/H2, Git ignore rules, OpenSpec.

---

### Task 1: 本地运行时配置和回归测试

**Files:**
- Create: `backend/src/test/java/com/nexumcraft/platform/config/LocalRuntimeStorageConfigurationTest.java`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/main/resources/application-dev.yml`
- Modify: `backend/src/main/resources/application-poc.yml`
- Modify: `backend/src/main/resources/application-test.yml`
- Modify: `backend/src/main/resources/application-prod.yml`

- [x] **Step 1: Write the failing configuration test**

  Load the five YAML resources with `YamlPropertySourceLoader`. Assert that dev and poc default expressions contain `NEXUM_RUNTIME_ROOT`, that the dedicated Skill and workspace-version variables are present as higher-priority fallbacks, that test keeps `java.io.tmpdir`, and that prod keeps required `${NEXUM_SKILL_STORAGE_ROOT}` and `${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT}` values.

- [x] **Step 2: Run the focused test to verify RED**

  Run:

  ```bash
  mvn -q -Dtest=LocalRuntimeStorageConfigurationTest test
  ```

  Expected: FAIL because the current YAML still defaults to `./runtime` separately and does not expose the unified root contract.

- [x] **Step 3: Implement the minimal configuration change**

  Use these expressions:

  ```yaml
  # application.yml
  logging:
    file:
      path: ${LOG_DIRECTORY:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/logs}
    archive:
      directory: ${LOG_ARCHIVE_DIRECTORY:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/logs/archive}

  # application-dev.yml
  nexum:
    root-directory: ${NEXUM_ROOT_DIRECTORY:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/data}
  dinghai:
    file-storage:
      local:
        root: ${NEXUM_SKILL_STORAGE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/skill-files}
      buckets:
        versions:
          local:
            root: ${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspace-version-blobs}

  # application-poc.yml
  spring:
    datasource:
      url: jdbc:sqlite:${NEXUM_POC_DB_PATH:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/nexum-craft.sqlite}
  nexum:
    root-directory: ${NEXUM_ROOT_DIRECTORY:${NEXUM_WORKSPACE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspaces}}
    workspace-root: ${NEXUM_WORKSPACE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspaces}
  dinghai:
    file-storage:
      local:
        root: ${NEXUM_SKILL_STORAGE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/skill-files}
      buckets:
        versions:
          local:
            root: ${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspace-version-blobs}
  ```

  Leave test temporary paths and prod required paths unchanged.

- [x] **Step 4: Run focused and broader verification**

  Run:

  ```bash
  mvn -q -Dtest=LocalRuntimeStorageConfigurationTest test
  mvn -q test
  mvn -q -DskipTests package
  ```

  Expected: all commands pass.

### Task 2: 仓库卫生、文档和本地数据迁移

**Files:**
- Modify: `.gitignore` managed block
- Modify: `.env.example`
- Modify: `README.md`
- Modify: `docs/operations/workspace-versioning-recovery.md`
- Modify: `docs/superpowers/specs/2026-12-11-local-runtime-outside-worktree-design.md`
- Modify: `openspec/changes/local-runtime-outside-worktree/*`

- [x] **Step 1: Update repository hygiene and environment contract**

  Add `runtime/` inside the managed `.gitignore` block. Add an absolute placeholder for `NEXUM_RUNTIME_ROOT` and local storage examples to `.env.example`; do not add secrets or actual machine paths.

- [x] **Step 2: Update startup and recovery documentation**

  Change the POC command to run from the repository root with `mvn -f backend/pom.xml spring-boot:run`. Document `NEXUM_RUNTIME_ROOT` and the one-time copy from `backend/runtime` to `runtime`, preserving object keys.

- [x] **Step 3: Verify ignore rules and hygiene**

  Run:

  ```bash
  mkdir -p runtime/skill-files runtime/workspace-version-blobs runtime/logs
  touch runtime/skill-files/example.zip runtime/nexum-craft.sqlite runtime/logs/app.log
  git check-ignore -v runtime/skill-files/example.zip runtime/nexum-craft.sqlite runtime/logs/app.log
  git status --porcelain
  git ls-files | rg -i '(^|/)(secrets?|artifacts?)/|(^|/)\.env([.]|$)|credentials|private[-_]?key' | rg -v '(^|/)\.env\.example$' || true
  ```

  Expected: all runtime samples are ignored and no secret files are tracked. Remove only the explicit test samples after verification.

- [x] **Step 4: Migrate and verify current local files**

  Stop the local backend, copy existing `backend/runtime` contents into root `runtime`, start from the repository root with the dev profile, and verify an existing object file by its original object key under `runtime/skill-files`. Do not fabricate the previously deleted `3138867d-...` object; record that it requires re-upload.

### Task 3: Final review and integration

**Files:**
- Review all files changed by Tasks 1–2.

- [x] **Step 1: Run plan and domain reviews**

  Check OpenSpec consistency, backend configuration safety, project hygiene, and code-review-spec requirements. Confirm no production default was weakened and no runtime artifact is staged.

- [x] **Step 2: Mark tasks and validate OpenSpec**

  Mark completed tasks immediately after their gates pass, then run:

  ```bash
  openspec validate local-runtime-outside-worktree --strict
  git diff --check
  ```

- [ ] **Step 3: Commit, merge, and verify**

  Commit with a full Chinese Conventional Commit and OpenSpec footer, merge into `develop` with `--no-ff`, verify ancestry, archive the OpenSpec change, and push the final `develop` branch.
