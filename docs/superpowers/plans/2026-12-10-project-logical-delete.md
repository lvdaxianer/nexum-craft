# Project Logical Delete Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将项目删除改为“仅已归档项目可删除”的逻辑删除，保留工作区与审计外键数据，并在前端归档管理中提供带二次确认的删除入口。

**Architecture:** 在 `projects` 表新增 `deleted/deleted_at/deleted_by` 并移除 `(platform_id, name)` 数据库唯一约束；`ProjectRepository` 统一过滤 `deleted=false`；`ProjectManagementService.delete` 将物理删除改为已归档校验 + 逻辑标记；前端在 `ProjectDrawer` 项目设置页对已归档项目开放删除确认。

**Tech Stack:** Java 21、Spring Boot 3、Spring Data JPA、Flyway、JUnit 5、MockMvc、Vue 3、TypeScript、Pinia、Element Plus、Vitest、OpenSpec。

---

### Task 1: OpenSpec 变更与项目软删除持久化基础

**Files:**
- Create: `openspec/changes/project-logical-delete/proposal.md`
- Create: `openspec/changes/project-logical-delete/specs/platform/project-archive-lifecycle/spec.md`
- Create: `backend/src/main/resources/db/migration/V27__project_logical_delete.sql`
- Modify: `backend/src/main/java/com/nexumcraft/platform/common/api/ApiErrorCode.java:51`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectConfiguration.java:20-102`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/repository/ProjectRepository.java:17-33`
- Test: `backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`

- [ ] **Step 1: 编写 OpenSpec 变更与失败测试**

创建 `openspec/changes/project-logical-delete/proposal.md`，说明将 `project-archive-management` 的“暂不永久删除”修订为“已归档项目可逻辑删除、同名可复用”。在 `specs/platform/project-archive-lifecycle/spec.md` 添加 Requirement：`Only archived projects can be logically deleted`，覆盖未归档拒绝删除、归档项目删除后列表/恢复/进入返回 `NOT_FOUND`、同名可重新创建。

在 `ProjectControllerTest` 新增测试：

```java
@Test
void shouldRejectDeletingActiveProject() throws Exception {
    UUID projectId = createProject("active-delete-guard");
    mockMvc.perform(delete("/api/v1/projects/{id}", projectId)
            .header("Authorization", bearerToken()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PROJECT_ARCHIVE_REQUIRED"));
    org.assertj.core.api.Assertions.assertThat(projectRepository.findByPlatformIdAndId(PLATFORM_ID, projectId))
        .isPresent();
}

@Test
void shouldLogicallyDeleteArchivedProjectAndAllowSameName() throws Exception {
    UUID projectId = createProject("reusable-name");
    createWorkspace(projectId, "ws-keep");
    mockMvc.perform(post("/api/v1/projects/{id}/archive", projectId)
            .header("Authorization", bearerToken()))
        .andExpect(status().isOk());
    mockMvc.perform(delete("/api/v1/projects/{id}", projectId)
            .header("Authorization", bearerToken()))
        .andExpect(status().isNoContent());

    org.assertj.core.api.Assertions.assertThat(projectRepository.findById(projectId)).isPresent();
    org.assertj.core.api.Assertions.assertThat(projectRepository.findById(projectId).get().isDeleted()).isTrue();
    mockMvc.perform(post("/api/v1/projects/{id}/restore", projectId)
            .header("Authorization", bearerToken()))
        .andExpect(status().isNotFound());
    UUID recreatedId = createProject("reusable-name");
    org.assertj.core.api.Assertions.assertThat(recreatedId).isNotEqualTo(projectId);
}
```

（复用 `ProjectControllerTest` 现有的 `bearerToken()` / 项目与工作区构造辅助方法；若无 `createWorkspace` 则直接使用已注入的 `WorkspaceRepository` 保存 `WorkspaceConfiguration`。）

- [ ] **Step 2: 运行测试确认 RED**

Run:

```bash
mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test
```

Expected: FAIL（编译报错 `isDeleted()` 不存在，或删除返回 200/物理删除报错）。

- [ ] **Step 3: 实现迁移脚本、错误码与实体/仓储过滤**

创建 `V27__project_logical_delete.sql`：

```sql
ALTER TABLE projects DROP CONSTRAINT uk_projects_platform_name;
ALTER TABLE projects ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE projects ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE projects ADD COLUMN deleted_by VARCHAR(128);
CREATE INDEX idx_projects_platform_deleted_archived
    ON projects (platform_id, deleted, archived, id);
```

在 `ApiErrorCode` 中 `PROJECT_ARCHIVED` 之后新增：

```java
/** 仅已归档项目允许删除。 */
PROJECT_ARCHIVE_REQUIRED(HttpStatus.CONFLICT, "PROJECT_ARCHIVE_REQUIRED", "请先归档项目后再删除"),
```

在 `ProjectConfiguration` 中移除 `@Table` 的 `uniqueConstraints`，新增字段与方法：

```java
@Column(nullable = false)
private boolean deleted;

@Column(name = "deleted_at")
private java.time.Instant deletedAt;

@Column(name = "deleted_by", length = 128)
private String deletedBy;

public boolean isDeleted() { return deleted; }

public void markDeleted(UUID actorId) {
    this.deleted = true;
    this.deletedAt = java.time.Instant.now();
    this.deletedBy = actorId.toString();
}
```

在 `ProjectRepository` 中将查询方法改为过滤未删除记录：

```java
List<ProjectConfiguration> findByPlatformIdAndDeletedFalseOrderByIdDesc(String platformId);

Optional<ProjectConfiguration> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id);

Optional<ProjectConfiguration> findByPlatformIdAndNameIgnoreCaseAndDeletedFalse(String platformId, String name);
```

同步更新 `ProjectManagementService` 与 `ProjectProvisioningService` 中的调用点（`findByPlatformIdAndIdAndDeletedFalse`、`findByPlatformIdAndNameIgnoreCaseAndDeletedFalse`、`findByPlatformIdAndDeletedFalseOrderByIdDesc`）。

- [ ] **Step 4: 运行迁移与仓储编译验证**

Run:

```bash
mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test
```

Expected: 实体与迁移可编译执行（删除用例因 Service 尚未实现而断言失败，或进入 Task 2 一并转绿）。

- [ ] **Step 5: Commit**

```bash
git add openspec/changes/project-logical-delete backend/src/main/resources/db/migration/V27__project_logical_delete.sql backend/src/main/java/com/nexumcraft/platform/common/api/ApiErrorCode.java backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectConfiguration.java backend/src/main/java/com/nexumcraft/platform/project/repository/ProjectRepository.java backend/src/main/java/com/nexumcraft/platform/project/service backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java
git commit -m "$(cat <<'EOF'
✨ feat(project): 增加项目逻辑删除字段与已归档删除错误码

新增 V27 迁移移除项目名数据库唯一约束，项目实体支持标记逻辑删除，
仓储查询统一排除已删除项目，并新增 OpenSpec 变更规格。

Refs: OpenSpec project-logical-delete task 1
EOF
)"
```

---

### Task 2: 后端逻辑删除服务与只读边界

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectManagementService.java:57-167`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectProvisioningService.java:166-228`
- Test: `backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`

- [ ] **Step 1: 补充恢复/进入已删除项目被拒的断言**

在 `ProjectControllerTest.shouldLogicallyDeleteArchivedProjectAndAllowSameName` 中追加：删除后调用 `GET /api/v1/projects/{id}` 返回 `404`，且 `workspaceRepository.findByPlatformIdAndProjectId(PLATFORM_ID, projectId)` 仍能查到原工作区记录（证明未物理级联删除）。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test`
Expected: FAIL（当前 `delete` 调用 `projectRepository.delete(project)` 且 `ensureWritable` 抛 `PROJECT_ARCHIVED`）。

- [ ] **Step 3: 实现逻辑删除与过滤**

将 `ProjectManagementService.delete` 替换为：

```java
@Transactional
public void delete(AuthenticatedUser actor, UUID id) {
    ProjectConfiguration project = findProject(actor, id);
    if (!project.isArchived()) {
        throw new ProjectException(ApiErrorCode.PROJECT_ARCHIVE_REQUIRED);
    }
    if (!project.isDeleted()) {
        project.markDeleted(actor.id());
        projectRepository.saveAndFlush(project);
    }
    auditService.record(actor, PROJECT_DELETED, id, "logical=true,project=" + project.getName());
}
```

将 `findProject` 改为 `projectRepository.findByPlatformIdAndIdAndDeletedFalse(platformId(), id)`；`list` 使用 `findByPlatformIdAndDeletedFalseOrderByIdDesc`；`ensureUniqueName` 使用 `findByPlatformIdAndNameIgnoreCaseAndDeletedFalse`。`restore` 复用 `findProject`，已删除项目自动返回 `NOT_FOUND`。

检查 `ProjectProvisioningService.retrySessionBinding` 中的项目查询改为 `findByPlatformIdAndIdAndDeletedFalse`，防止已删除项目的失败任务继续初始化会话。

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest,WorkspaceControllerTest test`
Expected: PASS。

- [ ] **Step 5: 同步 API 文档并 Commit**

更新 `apis/project-management.md` 的 `DELETE /api/v1/projects/{id}`：前置条件改为“仅已归档项目”，行为改为“逻辑删除，保留关联工作区与统计数据，不可恢复”。

```bash
git add backend/src/main/java/com/nexumcraft/platform/project/service backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java apis/project-management.md
git commit -m "$(cat <<'EOF'
🐛 fix(project): 修复项目物理删除外键冲突并改为已归档逻辑删除

原删除逻辑拒绝已归档项目且直接物理删除，存在工作区或统计数据时触发外键异常。
现仅允许已归档项目执行逻辑删除，列表、详情、恢复与重试均排除已删除项目。

Refs: OpenSpec project-logical-delete task 2
EOF
)"
```

---

### Task 3: 前端归档管理删除入口与状态同步

**Files:**
- Modify: `frontend/src/modules/project/api.ts:109-116`
- Modify: `frontend/src/modules/project/stores/project.store.ts:82-95,151`
- Modify: `frontend/src/modules/project/components/ProjectDrawer.vue:60-72,213-227`
- Test: `frontend/src/modules/project/stores/project.store.spec.ts`
- Test: `frontend/src/modules/project/components/ProjectDrawer.spec.ts`

- [ ] **Step 1: 编写前端失败测试**

在 `project.store.spec.ts` 新增：调用 `store.deleteProject('p-1')` 后 `projectState` 不再包含 `p-1`，且详情缓存被清理。
在 `ProjectDrawer.spec.ts` 新增：进行中项目不展示删除按钮；已归档项目点击 `drawer-delete-project` 出现确认区，确认后调用 `deleteProject` 并关闭抽屉/触发 `deleted` 事件；接口拒绝时展示 `actionError` 且保留项目。

- [ ] **Step 2: 运行前端测试确认 RED**

Run:

```bash
cd frontend && npm run test:unit -- src/modules/project/stores/project.store.spec.ts src/modules/project/components/ProjectDrawer.spec.ts
```

Expected: FAIL（`deleteProject` 未定义）。

- [ ] **Step 3: 实现 API、Store 与抽屉交互**

在 `api.ts` 新增：

```ts
export function deleteProjectRequest(projectId: string): Promise<void> {
  return apiClient.delete<void>(`/projects/${projectId}`)
}
```

在 `project.store.ts` 新增并导出 `deleteProject`：

```ts
async function deleteProject(id: string) {
  await deleteProjectRequest(id)
  projectState.value = projectState.value.filter((item) => item.id !== id)
  const next = { ...projectDetailStates.value }
  delete next[id]
  projectDetailStates.value = next
}
```

在 `ProjectDrawer.vue` 中新增状态与处理函数：

```ts
const confirmingProjectDelete = shallowRef(false)
const projectDeleting = shallowRef(false)
const emit = defineEmits<{ deleted: [id: string] }>()

async function confirmProjectDelete(): Promise<void> {
  if (!project.value || projectDeleting.value) return
  projectDeleting.value = true
  actionError.value = ''
  try {
    await projectStore.deleteProject(project.value.id)
    emit('deleted', project.value.id)
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : '删除失败，请重试。'
  } finally {
    projectDeleting.value = false
    confirmingProjectDelete.value = false
  }
}
```

在模板第 213-227 行：当 `project.archived` 为真时，在“恢复项目”按钮下方渲染危险区：

```vue
<div v-if="project.archived" class="lifecycle-block lifecycle-block--danger">
  <div>
    <strong>删除项目</strong>
    <p>仅已归档项目可删除。采用逻辑删除，历史工作区与统计数据保留备查，删除后不可恢复。</p>
  </div>
  <template v-if="!confirmingProjectDelete">
    <ElButton type="danger" plain data-testid="drawer-delete-project" @click="confirmingProjectDelete = true">删除项目</ElButton>
  </template>
  <template v-else>
    <div class="delete-confirm">
      <ElButton type="danger" :loading="projectDeleting" data-testid="drawer-confirm-delete-project" @click="confirmProjectDelete">确认删除</ElButton>
      <ElButton :disabled="projectDeleting" @click="confirmingProjectDelete = false">取消</ElButton>
    </div>
  </template>
</div>
<p v-else class="project-drawer__hint">归档后可删除项目；项目资料编辑能力将随后续版本开放。</p>
```

- [ ] **Step 4: 运行前端测试确认 GREEN**

Run: `cd frontend && npm run test:unit -- src/modules/project/stores/project.store.spec.ts src/modules/project/components/ProjectDrawer.spec.ts`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add frontend/src/modules/project/api.ts frontend/src/modules/project/stores/project.store.ts frontend/src/modules/project/components/ProjectDrawer.vue frontend/src/modules/project/stores/project.store.spec.ts frontend/src/modules/project/components/ProjectDrawer.spec.ts
git commit -m "$(cat <<'EOF'
✨ feat(project): 在归档项目设置中增加逻辑删除入口

前端新增删除项目 API 与 Store 清理逻辑，已归档项目可在设置页二次确认后删除，
失败时保留上下文并展示错误提示。

Refs: OpenSpec project-logical-delete task 3
EOF
)"
```

---

### Task 4: 全量回归与规格校验

**Files:**
- Modify: `openspec/changes/project-logical-delete/tasks.md`

- [ ] **Step 1: 执行全量验证**

Run:

```bash
mvn -q -f backend/pom.xml test
cd frontend && npm run typecheck && npm run test:unit && npm run build
openspec validate project-logical-delete --strict
```

Expected: 全部通过；`ProjectDrawer.vue` 旧的“永久删除将随后续版本开放”提示已移除。

- [ ] **Step 2: Commit**

```bash
git add openspec/changes/project-logical-delete/tasks.md
git commit -m "$(cat <<'EOF'
✅ test(project): 完成归档项目逻辑删除端到端回归验证

后端全量测试、前端类型检查、单测与生产构建通过，OpenSpec 严格校验通过。

Refs: OpenSpec project-logical-delete task 4
EOF
)"
```
