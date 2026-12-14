# Global Skill Source Root Fix Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 Global Skill 注册始终把直接包含 `SKILL.md` 的物化目录传给 nexum-ai，同时保留原始 ZIP 结构。

**Architecture:** 在 `GlobalSkillSourceProvisioner` 解压并原子替换物化目录后解析源根目录。扁平包使用物化根，单顶层目录包使用唯一子目录，调用方接口不变。

**Tech Stack:** Java 21、Spring Boot、JUnit 5、Maven、Nexum Runtime HTTP API。

---

### Task 1: 修正物化器的 Runtime 源根目录

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/skill/service/GlobalSkillSourceProvisioner.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/skill/service/GlobalSkillSourceProvisionerTest.java`

- [x] **Step 1: Write the failing test**

将现有单目录包测试改为断言返回值为 `root/.../v2/review`，并保留 `review/SKILL.md` 文件；新增扁平包测试断言返回值为 `root/.../v1` 且存在 `SKILL.md`。

- [x] **Step 2: Run the focused test and verify RED**

Run: `mvn -q -Dtest=GlobalSkillSourceProvisionerTest test`

Expected: 单目录包测试失败，因为当前实现返回 `.../v2` 而不是 `.../v2/review`。

- [x] **Step 3: Implement the minimal source-root resolver**

在解压和 `replaceTarget` 完成后调用私有解析方法：优先检查根 `SKILL.md`，否则读取唯一直接子目录并检查其 `SKILL.md`，否则抛出 `SKILL_PROVISION_FAILED`；`provision` 返回解析后的目录。

- [x] **Step 4: Run focused tests and verify GREEN**

Run: `mvn -q -Dtest=GlobalSkillSourceProvisionerTest,SkillGlobalReferenceServiceTest test`

Expected: 所有 focused tests 通过。

- [x] **Step 5: Run broader verification**

Run: `mvn -q test`

Expected: backend 全量测试通过。

- [x] **Step 6: Commit**

```bash
git add backend/src/main/java/com/nexumcraft/platform/skill/service/GlobalSkillSourceProvisioner.java backend/src/test/java/com/nexumcraft/platform/skill/service/GlobalSkillSourceProvisionerTest.java
git commit -m "🐛 fix(skill): 修正全局 Skill 源目录路径"
```

Footer: `Refs: OpenSpec global-skill-source-root-fix task 1`

### Task 2: 真实 Runtime 验证与收口

**Files:**
- Modify: `openspec/changes/global-skill-source-root-fix/tasks.md`
- Verify: local Runtime and Backend processes

- [x] **Step 1: Rebuild and restart the local backend from the task worktree**

Use the existing local Runtime at `http://127.0.0.1:4317`, preserve its token and local runtime root, and restart Spring Boot so it loads the task worktree classes.

- [x] **Step 2: Verify wrapped and flat source registration**

Use the Skill marketplace flow or the equivalent authenticated API and confirm Runtime receives a directory containing `SKILL.md`; confirm the Runtime response is successful and the Skill card reports `globalReferenced=true`.

- [x] **Step 3: Run audit checks**

Run `openspec validate global-skill-source-root-fix --strict`, `git diff --check`, the secret scan, and the applicable code-review/backend reliability checks.

- [ ] **Step 4: Archive, commit, merge and verify**

Mark all tasks complete, archive the OpenSpec change under the current date, commit the archive, merge the task branch into `develop`, verify clean status and ancestry, then remove the clean task worktree.
