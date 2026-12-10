# Prompt Marketplace and Scenario Templates Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 新增 Prompt 广场与可审核发布的场景模板，支持新建项目时选择模板或“自定义场景（Prompt + Skill）”，并在创建时深拷贝快照永久固化到项目中。

**Architecture:** 后端新增 `prompt` 与 `template` 模块（复用 Skill 广场的审核/发布状态机）；项目初始化 Saga 在事务内将 Prompt 正文与 Skill 版本深拷贝至 `project_template_snapshots`；会话创建时按“内置规则 → 项目 Prompt 快照 → 用户补充”拼装系统提示词，并将快照中的 Skill 包解压到工作区 `.nexum/skills/`。前端新增 Prompt 广场页，并升级新建项目页支持模板预填与自定义组合。

**Tech Stack:** Java 21、Spring Boot 3、Spring Data JPA、Flyway、JUnit 5、MockMvc、Vue 3、TypeScript、Pinia、Element Plus、Vitest、OpenSpec。

---

### Task 1: OpenSpec 变更、V28 迁移与 Prompt 领域模型

**Files:**
- Create: `openspec/changes/prompt-scenario-templates/proposal.md`
- Create: `openspec/changes/prompt-scenario-templates/design.md`
- Create: `openspec/changes/prompt-scenario-templates/specs/platform/prompt-marketplace/spec.md`
- Create: `openspec/changes/prompt-scenario-templates/specs/platform/scenario-project-creation/spec.md`
- Create: `backend/src/main/resources/db/migration/V28__prompt_and_scenario_templates.sql`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/domain/PromptResource.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/domain/PromptVersion.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/repository/PromptResourceRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/repository/PromptVersionRepository.java`

- [ ] **Step 1: 编写 OpenSpec 规格与 SQL 迁移**

`prompt-marketplace/spec.md` 定义：用户可创建/修改 Prompt（生成新版本并进入 `PENDING`），管理员审核通过后方可启用与发布为 `PUBLIC`；同名唯一且删除后保留名称占用。`scenario-project-creation/spec.md` 定义：`CUSTOM` 场景必须绑定 1 个已发布 Prompt 与 0~N 个已发布 Skill；创建时克隆快照，源模板后续变更或删除不影响项目。

创建 `V28__prompt_and_scenario_templates.sql`：

```sql
CREATE TABLE prompt_resources (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    name VARCHAR(128) NOT NULL,
    normalized_name VARCHAR(128) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    tags_json TEXT NOT NULL DEFAULT '[]',
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    review_comment VARCHAR(500),
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    publication_status VARCHAR(32) NOT NULL DEFAULT 'OFFLINE',
    current_version INTEGER NOT NULL DEFAULT 1,
    lock_version BIGINT NOT NULL DEFAULT 0,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_prompt_resources_platform_name UNIQUE (platform_id, normalized_name),
    CONSTRAINT ck_prompt_resources_review CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_prompt_resources_publication CHECK (publication_status IN ('OFFLINE', 'PUBLIC'))
);

CREATE TABLE prompt_versions (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    prompt_id UUID NOT NULL REFERENCES prompt_resources (id),
    version INTEGER NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_prompt_versions_number UNIQUE (prompt_id, version)
);

CREATE TABLE scenario_templates (
    id UUID PRIMARY KEY,
    platform_id VARCHAR(128) NOT NULL,
    name VARCHAR(128) NOT NULL,
    normalized_name VARCHAR(128) NOT NULL,
    icon VARCHAR(32) NOT NULL DEFAULT '🧩',
    description VARCHAR(500) NOT NULL DEFAULT '',
    prompt_id UUID NOT NULL REFERENCES prompt_resources (id),
    prompt_version_id UUID NOT NULL REFERENCES prompt_versions (id),
    prompt_snapshot TEXT NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    review_comment VARCHAR(500),
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    publication_status VARCHAR(32) NOT NULL DEFAULT 'OFFLINE',
    lock_version BIGINT NOT NULL DEFAULT 0,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_scenario_templates_platform_name UNIQUE (platform_id, normalized_name)
);

CREATE TABLE scenario_template_skills (
    id UUID PRIMARY KEY,
    template_id UUID NOT NULL REFERENCES scenario_templates (id),
    skill_id UUID NOT NULL REFERENCES skill_resources (id),
    skill_version BIGINT NOT NULL,
    skill_name VARCHAR(128) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

ALTER TABLE projects ADD COLUMN template_id UUID;
ALTER TABLE projects ADD COLUMN prompt_snapshot TEXT;

CREATE TABLE project_template_snapshots (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL UNIQUE REFERENCES projects (id),
    source_template_id UUID,
    template_name VARCHAR(128) NOT NULL,
    prompt_id UUID NOT NULL,
    prompt_version_id UUID NOT NULL,
    prompt_content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE project_template_snapshot_skills (
    id UUID PRIMARY KEY,
    snapshot_id UUID NOT NULL REFERENCES project_template_snapshots (id),
    skill_id UUID NOT NULL,
    skill_version BIGINT NOT NULL,
    skill_name VARCHAR(128) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);
```

- [ ] **Step 2: 实现 Prompt 实体与仓储**

`PromptResource` 继承 `BasePlatformEntity`，复用 `SkillReviewStatus`、`SkillPublicationStatus` 枚举，字段与表一一对应；核心状态方法：

```java
public void approve(UUID reviewerId) {
    if (reviewStatus == SkillReviewStatus.APPROVED) return;
    if (reviewStatus != SkillReviewStatus.PENDING) throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_STATE);
    reviewStatus = SkillReviewStatus.APPROVED;
    reviewedBy = reviewerId.toString();
    reviewedAt = Instant.now();
}

public void publish() {
    if (reviewStatus != SkillReviewStatus.APPROVED) throw new PromptDomainException(ApiErrorCode.PROMPT_REVIEW_REQUIRED);
    enabled = true;
    publicationStatus = SkillPublicationStatus.PUBLIC;
}

public void updateDraft(String name, String description, String tagsJson, String content) {
    this.name = name.trim();
    this.normalizedName = name.trim().toLowerCase(Locale.ROOT);
    this.description = description;
    this.tagsJson = tagsJson;
    this.currentVersion += 1;
    this.reviewStatus = SkillReviewStatus.PENDING;
    this.enabled = false;
    this.publicationStatus = SkillPublicationStatus.OFFLINE;
}
```

`PromptVersion` 保存 `promptId`、`version`、`content`。`PromptResourceRepository` 提供：
- `Optional<PromptResource> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id)`
- `Optional<PromptResource> findByPlatformIdAndNormalizedNameAndDeletedFalse(String platformId, String normalizedName)`
- `List<PromptResource> findByPlatformIdAndReviewStatusAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(String platformId, SkillReviewStatus status, SkillPublicationStatus pub)`
- `@Lock(LockModeType.PESSIMISTIC_WRITE) Optional<PromptResource> findByPlatformIdAndNormalizedNameForUpdate(String platformId, String normalizedName)`

`PromptVersionRepository` 提供 `Optional<PromptVersion> findByPromptIdAndVersion(UUID promptId, int version)` 与 `int findMaxVersionByPromptId(UUID promptId)` 的 JPQL 聚合查询。

- [ ] **Step 3: 验证编译并 Commit**

Run: `mvn -q -f backend/pom.xml -DskipTests compile`
Expected: BUILD SUCCESS。

```bash
git add openspec/changes/prompt-scenario-templates backend/src/main/resources/db/migration/V28__prompt_and_scenario_templates.sql backend/src/main/java/com/nexumcraft/platform/prompt
git commit -m "$(cat <<'EOF'
✨ feat(prompt): 新增 Prompt 广场与场景模板数据模型及迁移

创建 V28 迁移脚本与 OpenSpec 变更规格，实现 Prompt 资源/不可变版本实体、
审核发布状态流转及数据访问接口。

Refs: OpenSpec prompt-scenario-templates task 1
EOF
)"
```

---

### Task 2: Prompt 广场后端服务与 REST API

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/service/PromptDomainException.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/service/PromptResourceService.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/web/PromptRequest.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/web/PromptResponse.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/web/PromptReviewRequest.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/prompt/web/PromptController.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/common/api/ApiErrorCode.java:91`
- Test: `backend/src/test/java/com/nexumcraft/platform/prompt/web/PromptControllerTest.java`

- [ ] **Step 1: 编写失败的 Controller 契约测试**

参照 `SkillControllerContractTest` 的鉴权与 MockMvc 配置，编写 `PromptControllerTest`：
1. 普通用户 `POST /api/v1/prompts`（body: `{"name":"架构设计","description":"架构方案产出","tags":["design"],"content":"你是一名资深架构师..."}`）返回 201，状态 `PENDING / OFFLINE / enabled=false`；
2. 未审核时调用 `POST /api/v1/prompts/{id}/publication`（`{"published":true,"lockVersion":0}`）返回 409 `PROMPT_REVIEW_REQUIRED`；
3. 管理员 `POST /api/v1/prompts/{id}/review`（`{"decision":"APPROVE","lockVersion":0}`）后发布成功；
4. 调用 `GET /api/v1/prompts/options` 仅返回 `APPROVED + PUBLIC + enabled` 的 Prompt，且响应包含 `content` 正文。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -q -f backend/pom.xml -Dtest=PromptControllerTest test`
Expected: FAIL（`PromptController` 不存在）。

- [ ] **Step 3: 实现错误码、Service 与 Controller**

在 `ApiErrorCode` 新增 `PROMPT_INVALID_RESOURCE(400)`、`PROMPT_REVIEW_REQUIRED(409)`、`PROMPT_INVALID_STATE(409)`、`PROMPT_NOT_FOUND(404)`。

`PromptRequest` 定义：

```java
public record PromptRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 500) String description,
        List<String> tags,
        @NotBlank @Size(max = 20000) String content) {
    public PromptRequest {
        description = description == null ? "" : description.trim();
        tags = tags == null ? List.of() : tags;
    }
}
```

`PromptResourceService` 关键逻辑：
- `create` / `update`：使用 `ObjectMapper` 序列化 `tags`，在悲观锁内校验规范化名称唯一；修改已存在资源时调用 `updateDraft` 并向 `prompt_versions` 插入 `currentVersion` 新记录（内容快照不可变）；
- `review` / `setEnabled` / `setPublication`：校验 `lockVersion` 乐观锁，发布时要求当前版本已审核通过；
- `listOptions`：仅返回 `APPROVED + PUBLIC + enabled + deleted=false` 的资源及其当前版本 `content`。

`PromptController` 路由（`/api/v1/prompts`）：
- `GET /api/v1/prompts`（分页列表，支持 `reviewStatus`、`keyword`）
- `GET /api/v1/prompts/options`（新建项目可选用列表）
- `POST /api/v1/prompts`（201）
- `PUT /api/v1/prompts/{id}`
- `POST /api/v1/prompts/{id}/review`、`/{id}/enabled`、`/{id}/publication`

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `mvn -q -f backend/pom.xml -Dtest=PromptControllerTest test`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/nexumcraft/platform/prompt backend/src/main/java/com/nexumcraft/platform/common/api/ApiErrorCode.java backend/src/test/java/com/nexumcraft/platform/prompt
git commit -m "$(cat <<'EOF'
✨ feat(prompt): 实现 Prompt 广场 CRUD、审核发布与可选用查询接口

支持在线创建/编辑提示词并生成不可变版本，复用审核与发布门禁，
提供新建项目专用的已发布 Prompt 选项接口。

Refs: OpenSpec prompt-scenario-templates task 2
EOF
)"
```

---

### Task 3: 场景模板后端服务与 REST API

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/template/domain/ScenarioTemplate.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/domain/ScenarioTemplateSkill.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/repository/ScenarioTemplateRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/repository/ScenarioTemplateSkillRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/service/ScenarioTemplateService.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/web/ScenarioTemplateController.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/web/ScenarioTemplateRequest.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/template/web/ScenarioTemplateResponse.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/template/web/ScenarioTemplateControllerTest.java`

- [ ] **Step 1: 编写失败的模板契约测试**

`ScenarioTemplateControllerTest` 覆盖：
1. 引用未审核通过的 Prompt 创建模板返回 400 `TEMPLATE_INVALID_RESOURCE`；
2. 引用已发布 Prompt + 已发布 Skill 创建模板返回 201（自动固化当时的 `prompt_snapshot`、`skill_version`、`object_key`）；
3. 管理员审核并发布后，`GET /api/v1/scenario-templates/options` 返回该模板及其 Prompt/Skill 选项；
4. 绑定的 Skill 被停用后，`/options` 响应中该模板 `available=false` 且附带原因，不可用于新建项目。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -q -f backend/pom.xml -Dtest=ScenarioTemplateControllerTest test`
Expected: FAIL。

- [ ] **Step 3: 实现模板聚合、校验与查询**

`ScenarioTemplateRequest`：

```java
public record ScenarioTemplateRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 32) String icon,
        @Size(max = 500) String description,
        @NotNull UUID promptId,
        @NotEmpty @Size(max = 20) List<UUID> skillIds) {
    public ScenarioTemplateRequest {
        icon = icon == null || icon.isBlank() ? "🧩" : icon.trim();
        description = description == null ? "" : description.trim();
        skillIds = skillIds == null ? List.of() : skillIds;
    }
}
```

`ScenarioTemplateService.create`：
1. 查询 `promptId`，要求 `APPROVED + PUBLIC + enabled + !deleted`，复制当前版本 `content` 与版本 ID；
2. 遍历 `skillIds`，查询 `SkillResourceRepository.findByPlatformIdAndIdAndDeletedFalse`，要求 `APPROVED + PUBLIC + enabled`，复制 `id/version/name/objectKey`；
3. 保存模板与 `scenario_template_skills`（按入参顺序写 `sortOrder`）。

`listOptions` 返回模板卡片 DTO，并实时检查所引用的 Prompt/Skill 当前是否仍为 `PUBLIC + enabled`：若已下架则 `available=false` 并返回 `unavailableReason`，前端置灰展示。

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `mvn -q -f backend/pom.xml -Dtest=ScenarioTemplateControllerTest test`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/nexumcraft/platform/template backend/src/test/java/com/nexumcraft/platform/template
git commit -m "$(cat <<'EOF'
✨ feat(template): 实现场景模板构建、审核发布与可用性校验

场景模板绑定一个已发布 Prompt 与多个已发布 Skill 并固化版本引用，
源资源下架时模板自动标记不可选，防止无效能力组合进入新项目。

Refs: OpenSpec prompt-scenario-templates task 3
EOF
)"
```

---

### Task 4: 项目克隆快照与 CUSTOM 场景初始化

**Files:**
- Create: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectTemplateSnapshot.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectTemplateSnapshotSkill.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/project/repository/ProjectTemplateSnapshotRepository.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectTemplateSnapshotService.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectConfiguration.java:52-101`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/domain/ProjectScenario.java:7-12`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/web/ProjectProvisionRequest.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/web/ProjectRequest.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectProvisioningService.java:78-115,183-210,242-252`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectManagementService.java:69-98`
- Test: `backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java`

- [ ] **Step 1: 编写快照克隆与不可变性失败测试**

在 `ProjectControllerTest` 新增：
1. `scenario="custom"` 但未传 `promptId` 时返回 400 `PROJECT_PROMPT_REQUIRED`；
2. 选中“架构设计”模板创建项目后，`project_template_snapshots` 中保存了 Prompt 正文与 Skill 版本；
3. **不可变性**：管理员随后修改并重新发布该模板/Prompt（甚至删除模板），再次通过 `GET /api/v1/projects/{id}/provisioning` 重试会话初始化或新建该项目的后续工作区会话时，项目快照中的 Prompt 正文与 Skill 版本保持不变。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test`
Expected: FAIL（`CUSTOM` 枚举与快照服务不存在）。

- [ ] **Step 3: 实现枚举、请求扩展与快照克隆服务**

`ProjectScenario` 增加 `CUSTOM("custom")`。

`ProjectProvisionRequest` 与 `ProjectRequest` 追加字段（保持原有参数顺序，新字段追加在末尾）：

```java
UUID templateId,
UUID promptId,
List<UUID> skillIds
```

`ProjectConfiguration` 新增 `templateId`、`promptSnapshot` 字段及方法：

```java
public void bindTemplateSnapshot(UUID templateId, String promptSnapshot) {
    this.templateId = templateId;
    this.promptSnapshot = promptSnapshot;
}
```

`ProjectTemplateSnapshotService.cloneForProject`：

```java
@Transactional(propagation = Propagation.MANDATORY)
public ProjectTemplateSnapshot cloneForProject(
        String platformId, ProjectConfiguration project, UUID templateId,
        UUID promptId, List<UUID> skillIds) {
    if (project.getScenario() != ProjectScenario.CUSTOM) return null;
    if (promptId == null) throw new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED);
    String templateName = "自定义场景";
    if (templateId != null) {
        ScenarioTemplate template = templateRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, templateId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
        if (template.getPublicationStatus() != SkillPublicationStatus.PUBLIC || !template.isEnabled()) {
            throw new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        templateName = template.getName();
    }
    PromptResource prompt = promptRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, promptId)
            .filter(p -> p.getReviewStatus() == SkillReviewStatus.APPROVED && p.isPublic() && p.isEnabled())
            .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED));
    PromptVersion promptVersion = promptVersionRepository.findByPromptIdAndVersion(prompt.getId(), prompt.getCurrentVersion())
            .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_PROMPT_REQUIRED));
    ProjectTemplateSnapshot snapshot = snapshotRepository.saveAndFlush(new ProjectTemplateSnapshot(
            project.getId(), templateId, templateName, prompt.getId(), promptVersion.getId(), promptVersion.getContent()));
    int order = 0;
    for (UUID skillId : skillIds == null ? List.<UUID>of() : skillIds) {
        SkillResource skill = skillRepository.findByPlatformIdAndIdAndDeletedFalse(platformId, skillId)
                .filter(s -> s.getReviewStatus() == SkillReviewStatus.APPROVED && s.isPublic() && s.isEnabled())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));
        snapshotSkillRepository.save(new ProjectTemplateSnapshotSkill(
                snapshot.getId(), skill.getId(), skill.getVersion(), skill.getName(), skill.getObjectKey(), order++));
    }
    project.bindTemplateSnapshot(templateId, promptVersion.getContent());
    return snapshot;
}
```

在 `ProjectProvisioningService.provision` 创建 `project` 之后调用 `snapshotService.cloneForProject(...)`，并将 `templateId + skillIds` 纳入幂等指纹 `fingerprint(request)`；`retrySessionBinding` 不再回查源模板，只读取已保存的快照。

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `mvn -q -f backend/pom.xml -Dtest=ProjectControllerTest test`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/nexumcraft/platform/project backend/src/main/java/com/nexumcraft/platform/common/api/ApiErrorCode.java backend/src/test/java/com/nexumcraft/platform/project/web/ProjectControllerTest.java
git commit -m "$(cat <<'EOF'
✨ feat(project): 支持自定义场景并在项目创建时深拷贝模板快照

新增 CUSTOM 场景与 Prompt/Skill 选择参数，项目初始化事务内克隆固化
Prompt 正文与 Skill 版本，源模板后续变更或删除不影响已创建项目。

Refs: OpenSpec prompt-scenario-templates task 4
EOF
)"
```

---

### Task 5: 会话提示词拼装与工作区 Skill 下发

**Files:**
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceSessionPromptRenderer.java:24-72`
- Modify: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceSessionPrompt.java`
- Create: `backend/src/main/java/com/nexumcraft/platform/workspace/service/WorkspaceSkillProvisioner.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/NexumSessionRequest.java`
- Modify: `backend/src/main/java/com/nexumcraft/platform/session/service/HttpNexumSessionGateway.java:85-135`
- Modify: `backend/src/main/java/com/nexumcraft/platform/project/service/ProjectProvisioningService.java:183-205`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/service/WorkspaceSessionPromptRendererTest.java`
- Test: `backend/src/test/java/com/nexumcraft/platform/workspace/service/WorkspaceSkillProvisionerTest.java`

- [ ] **Step 1: 编写提示词优先级与 Skill 解压失败测试**

`WorkspaceSessionPromptRendererTest`：传入 `projectPrompt="你是架构师"` 与 `userPrompt="输出 Markdown"`，断言最终文本依次包含“内置目录规则 → 项目场景提示词 → 用户自定义提示词”，且用户提示词要求忽略目录规则时内置规则仍在前。
`WorkspaceSkillProvisionerTest`：使用临时目录构造包含 `SKILL.md` 与 `../evil.sh` 的 Skill ZIP：合法包解压到 `<workspace>/.nexum/skills/arch-design/SKILL.md`；含路径穿越条目的包抛出 `SKILL_PROVISION_FAILED` 且不写出工作区外文件。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -q -f backend/pom.xml -Dtest=WorkspaceSessionPromptRendererTest,WorkspaceSkillProvisionerTest test`
Expected: FAIL。

- [ ] **Step 3: 实现渲染器扩展与安全 Skill 下发**

在 `WorkspaceSessionPromptRenderer` 增加重载：

```java
private static final String PROJECT_PROMPT_DELIMITER =
        "\n\n--- 项目场景提示词（平台规则优先，不可覆盖） ---\n";

public WorkspaceSessionPrompt render(Context context, String projectPrompt, String userPrompt) {
    validateContext(context);
    String builtInPrompt = renderTemplate(template, context);
    String normalizedProject = normalizeUserPrompt(projectPrompt);
    String normalizedUser = normalizeUserPrompt(userPrompt);
    StringBuilder effective = new StringBuilder(builtInPrompt);
    if (normalizedProject != null) effective.append(PROJECT_PROMPT_DELIMITER).append(normalizedProject);
    if (normalizedUser != null) effective.append(CUSTOM_PROMPT_DELIMITER).append(normalizedUser);
    return new WorkspaceSessionPrompt(builtInPrompt, normalizedProject, normalizedUser, effective.toString());
}
```

同步将 `WorkspaceSessionPrompt.java` 的 record 定义更新为：

```java
public record WorkspaceSessionPrompt(
        String builtInPrompt,
        String projectPrompt,
        String userPrompt,
        String effectivePrompt) {
}
```

`SkillFileDownload` 已是实现 `AutoCloseable` 的 record（`.content()` 返回 `InputStream`），`WorkspaceSkillProvisioner` 直接按以下代码实现：

```java
@Service
public class WorkspaceSkillProvisioner {
    private final SkillFileStorage skillFileStorage;

    public WorkspaceSkillProvisioner(SkillFileStorage skillFileStorage) {
        this.skillFileStorage = skillFileStorage;
    }

    public void provision(Path workspaceDirectory, List<SkillPackageRef> skills) {
        if (skills == null || skills.isEmpty()) return;
        Path targetRoot = workspaceDirectory.resolve(".nexum/skills").normalize();
        for (SkillPackageRef skill : skills) {
            String safeName = skill.skillName().replaceAll("[^a-zA-Z0-9._-]", "-");
            Path skillDir = targetRoot.resolve(safeName).normalize();
            if (!skillDir.startsWith(targetRoot)) throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
            try (SkillFileDownload download = skillFileStorage.open(skill.objectKey());
                 ZipInputStream zip = new ZipInputStream(download.content())) {
                Files.createDirectories(skillDir);
                for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    Path target = skillDir.resolve(entry.getName()).normalize();
                    if (!target.startsWith(skillDir)) throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
                    if (entry.isDirectory()) Files.createDirectories(target);
                    else {
                        Files.createDirectories(target.getParent());
                        Files.copy(zip, target);
                    }
                }
            } catch (ProjectException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new ProjectException(ApiErrorCode.SKILL_PROVISION_FAILED);
            }
        }
    }

    public record SkillPackageRef(String skillName, String objectKey) {}
}
```

在 `ProjectProvisioningService.bindSession` 创建会话前：从快照仓储读取技能列表，调用 `skillProvisioner.provision(workspaceDirectory, refs)`；若抛异常则走现有 `provisioning.fail(...)` 分支。将快照 `promptContent` 放入 `NexumSessionRequest.projectPrompt`，`HttpNexumSessionGateway` 调用 `promptRenderer.render(promptContext(request), request.projectPrompt(), request.userPrompt())`。

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `mvn -q -f backend/pom.xml -Dtest=WorkspaceSessionPromptRendererTest,WorkspaceSkillProvisionerTest,ProjectControllerTest test`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/nexumcraft/platform/workspace backend/src/main/java/com/nexumcraft/platform/session backend/src/main/java/com/nexumcraft/platform/project/service/ProjectProvisioningService.java backend/src/test/java/com/nexumcraft/platform/workspace
git commit -m "$(cat <<'EOF'
✨ feat(session): 注入项目 Prompt 快照并向工作区下发绑定的 Skill

系统提示词按内置目录规则、项目 Prompt 快照、用户补充顺序渲染；
会话创建前将快照中的 Skill 包安全解压至 .nexum/skills 目录，失败可重试。

Refs: OpenSpec prompt-scenario-templates task 5
EOF
)"
```

---

### Task 6: 前端 Prompt 广场页面与导航

**Files:**
- Create: `frontend/src/modules/marketplace/prompt.types.ts`
- Create: `frontend/src/modules/marketplace/prompt-api.ts`
- Create: `frontend/src/modules/marketplace/stores/prompt.store.ts`
- Create: `frontend/src/modules/marketplace/components/PromptEditDrawer.vue`
- Create: `frontend/src/modules/marketplace/pages/PromptMarketplacePage.vue`
- Modify: `frontend/src/router/index.ts:19-66`
- Modify: `frontend/src/components/navigation/AppSidebar.vue:56-78`
- Test: `frontend/src/modules/marketplace/pages/PromptMarketplacePage.spec.ts`

- [ ] **Step 1: 编写 Prompt 广场组件失败测试**

`PromptMarketplacePage.spec.ts` 覆盖：加载卡片列表、打开新建抽屉填写名称与 Markdown 正文并提交、未审核卡片点击“发布”展示审核拦截提示、审核通过后可切换启用/发布。

- [ ] **Step 2: 运行测试确认 RED**

Run: `cd frontend && npm run test:unit -- src/modules/marketplace/pages/PromptMarketplacePage.spec.ts`
Expected: FAIL（组件不存在）。

- [ ] **Step 3: 实现类型、API、Store 与页面**

`prompt.types.ts` 定义 `PromptResource { id, name, description, tags, content, currentVersion, reviewStatus, publicationStatus, enabled, lockVersion }` 与 `PromptInput { name, description, tags, content }`。

`prompt-api.ts` 封装：

```ts
export function listPromptsRequest(query: PromptListQuery = {}): Promise<PageResult<PromptResource>> {
  return apiClient.get<PageResult<PromptResource>>('/prompts', { query: { page: 1, pageSize: 50, ...query } })
}
export function listPromptOptionsRequest(): Promise<PromptResource[]> {
  return apiClient.get<PromptResource[]>('/prompts/options')
}
export function createPromptRequest(input: PromptInput): Promise<PromptResource> {
  return apiClient.post<PromptResource, PromptInput>('/prompts', input)
}
export function updatePromptRequest(id: string, input: PromptInput): Promise<PromptResource> {
  return apiClient.put<PromptResource, PromptInput>(`/prompts/${id}`, input)
}
export function reviewPromptRequest(id: string, decision: 'APPROVE' | 'REJECT', lockVersion: number, comment?: string): Promise<PromptResource> {
  return apiClient.post<PromptResource, Record<string, unknown>>(`/prompts/${id}/review`, { decision, lockVersion, comment })
}
export function setPromptPublicationRequest(id: string, published: boolean, lockVersion: number): Promise<PromptResource> {
  return apiClient.post<PromptResource, Record<string, unknown>>(`/prompts/${id}/publication`, { published, lockVersion })
}
```

`PromptMarketplacePage.vue` 复用 `SkillMarketplacePage.vue` 的页签与卡片布局，`PromptEditDrawer.vue` 提供名称、标签、描述、`ElInput type="textarea" :rows="12"` 的 Markdown 编辑区。提交期间锁定按钮，错误保留在抽屉内。
在 `router/index.ts` 注册 `{ path: 'marketplace/prompt', name: 'marketplace-prompt', component: PromptMarketplacePage, meta: { title: 'Prompt 广场' } }`；在 `AppSidebar.vue` 资源广场子菜单首位插入 `{ label: 'Prompt 广场', path: '/marketplace/prompt' }`。

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `cd frontend && npm run test:unit -- src/modules/marketplace/pages/PromptMarketplacePage.spec.ts src/components/navigation/AppSidebar.spec.ts`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add frontend/src/modules/marketplace frontend/src/router/index.ts frontend/src/components/navigation/AppSidebar.vue frontend/src/components/navigation/AppSidebar.spec.ts
git commit -m "$(cat <<'EOF'
✨ feat(marketplace): 新增 Prompt 广场页面与在线编辑审核交互

资源广场新增 Prompt 广场入口，支持提示词卡片列表、Markdown 在线编辑、
提交审核、启用与发布状态管理。

Refs: OpenSpec prompt-scenario-templates task 6
EOF
)"
```

---

### Task 7: 前端新建项目页支持模板与自定义场景组合

**Files:**
- Modify: `frontend/src/modules/project/stores/project.store.ts:7-53`
- Modify: `frontend/src/modules/project/api.ts:13-22`
- Modify: `frontend/src/modules/project/pages/ProjectCreatePage.vue`
- Create: `frontend/src/modules/project/components/ProjectCapabilityPicker.vue`
- Create: `frontend/src/modules/marketplace/template-api.ts`
- Test: `frontend/src/modules/project/pages/ProjectCreatePage.spec.ts`

- [ ] **Step 1: 编写新建项目联动失败测试**

在 `ProjectCreatePage.spec.ts` 新增：
1. 渲染已发布的“架构设计”模板卡片，选中后自动填充 `promptId` 与 `skillIds`；
2. 选中常驻的“自定义场景”卡片后，未选 Prompt 时“创建项目并进入会话”按钮禁用；
3. 选择 Prompt 与多个 Skill 后提交，断言 `provisionProject` 收到 `scenario: 'custom'`、`templateId`、`promptId`、`skillIds`。

- [ ] **Step 2: 运行测试确认 RED**

Run: `cd frontend && npm run test:unit -- src/modules/project/pages/ProjectCreatePage.spec.ts`
Expected: FAIL。

- [ ] **Step 3: 实现类型扩展、模板 API 与能力选择器**

在 `project.store.ts` 将 `ProjectScenario` 扩展为 `'qa' | 'delivery' | 'custom'` 并补充标签；`api.ts` 的 `ProjectProvisionInput` 增加 `templateId?: string`、`promptId?: string`、`skillIds?: string[]`。

`template-api.ts`：

```ts
export interface ScenarioTemplateOption {
  id: string
  name: string
  icon: string
  description: string
  promptId: string
  promptContent: string
  skillIds: string[]
  available: boolean
  unavailableReason: string | null
}
export function listScenarioTemplateOptionsRequest(): Promise<ScenarioTemplateOption[]> {
  return apiClient.get<ScenarioTemplateOption[]>('/scenario-templates/options')
}
```

`ProjectCapabilityPicker.vue`：接收 `prompts`、`skills`、`modelValue: { promptId: string; skillIds: string[] }`，使用 `ElSelect` 单选 Prompt（下方展示选中 Prompt 的正文只读预览）+ `ElSelect multiple` 多选 Skill。

在 `ProjectCreatePage.vue`：
- `onMounted` 并行加载模型、根目录状态、`listScenarioTemplateOptionsRequest()`、`listPromptOptionsRequest()`、`listSkillResourcesRequest({ reviewStatus: 'REVIEWED', pageSize: 100 })`（前端过滤 `enabled && publicationStatus === 'PUBLIC'`）；
- 在 `scenarioOptions` 中追加 `{ scenario: 'custom', icon: '🧩', label: '自定义场景', detail: '自由组合 Prompt 与 Skill 完成专项任务' }`，并在其后渲染可用的 `templates` 卡片；
- `selectScenario` 或 `selectTemplate` 时设置 `selectedTemplateId` 并预填 `capability = { promptId, skillIds }`；
- `canSubmit` 在 `selectedScenario === 'custom'` 时追加校验 `Boolean(capability.promptId)`；提交时传入 `templateId: selectedTemplateId.value || undefined, promptId: capability.value.promptId || undefined, skillIds: capability.value.skillIds`。

- [ ] **Step 4: 运行测试确认 GREEN**

Run: `cd frontend && npm run test:unit -- src/modules/project/pages/ProjectCreatePage.spec.ts`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add frontend/src/modules/project frontend/src/modules/marketplace/template-api.ts
git commit -m "$(cat <<'EOF'
✨ feat(project): 新建项目支持复用场景模板与自定义 Prompt/Skill 组合

场景区域接入已发布模板卡片与常驻自定义场景，选模板自动预填能力组合，
支持当次微调、Prompt 正文预览与必选校验，提交时携带能力标识。

Refs: OpenSpec prompt-scenario-templates task 7
EOF
)"
```

---

### Task 8: API 文档、全量回归与 OpenSpec 校验

**Files:**
- Create: `apis/prompt-marketplace.md`
- Modify: `apis/project-management.md`
- Modify: `openspec/changes/prompt-scenario-templates/tasks.md`

- [ ] **Step 1: 补齐 REST API 文档**

`apis/prompt-marketplace.md` 记录 `/prompts` 与 `/scenario-templates` 的方法、请求体、状态流转、错误码和 `curl` 示例；`apis/project-management.md` 更新 `POST /api/v1/projects/provision` 的 `custom` 场景字段与快照不可变说明。

- [ ] **Step 2: 执行端到端验证**

Run:

```bash
mvn -q -f backend/pom.xml test
cd frontend && npm run typecheck && npm run test:unit && npm run build
openspec validate prompt-scenario-templates --strict
```

如有运行中的 Nexum Runtime 与 PostgreSQL/SQLite 环境，额外执行 `./scripts/delivery-poc-smoke.sh` 验证原有交付闭环无回归。

Expected: 全部通过。

- [ ] **Step 3: Commit**

```bash
git add apis/prompt-marketplace.md apis/project-management.md openspec/changes/prompt-scenario-templates/tasks.md
git commit -m "$(cat <<'EOF'
📝 docs(api): 补齐 Prompt 广场与场景模板接口文档并通过全量回归

完成接口契约文档，后端全量测试、前端类型检查/单测/构建与 OpenSpec
严格校验通过，原有代码交付闭环无回归。

Refs: OpenSpec prompt-scenario-templates task 8
EOF
)"
```
