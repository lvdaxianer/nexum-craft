# Prompt 广场、场景模板与归档项目逻辑删除设计

## 目标

将平台从“前端写死的项目场景”升级为“广场沉淀 Prompt 与 Skill，场景模板组合能力，新建项目时克隆固化模板快照”的模式；同时补齐已归档项目的逻辑删除能力，消除现有物理删除在外键约束下报错且拒绝已归档项目的问题。

## 背景与现状

- 新建项目页（`frontend/src/modules/project/pages/ProjectCreatePage.vue`）的场景卡片写死在前端：仅“代码交付（`delivery`）”和“AI 问答（`qa`）”可用，其余 6 个场景为“即将上线”占位。
- 后端 `ProjectScenario` 枚举仅包含 `QA`、`DELIVERY`；会话创建时 `WorkspaceSessionPromptRenderer` 只拼接“平台内置目录规则 + 用户补充提示词”，尚无项目级 Prompt 模板与 Skill 绑定注入链路。
- Skill 广场已具备 ZIP 上传、不可变版本、审核（`PENDING/APPROVED/REJECTED`）、启停、发布（`OFFLINE/PUBLIC`）和逻辑删除（`deleted`）能力，Skill 包文件保存在 `NEXUM_SKILL_STORAGE_ROOT`。
- 后端 `DELETE /api/v1/projects/{id}` 当前调用 `projectRepository.delete(project)` 做物理删除，且前置 `ensureWritable` 会拒绝已归档项目；由于 `workspaces`、`token_usage_events` 等表外键引用 `projects(id)`，有关联数据时物理删除必然失败。

## 已确认的核心共识

### 1. 已归档项目可删除，且仅允许逻辑删除

- **前置条件**：只有“已归档”的项目允许删除；未归档项目必须先归档。
- **删除方式**：在 `projects` 表增加 `deleted`、`deleted_at`、`deleted_by` 字段做逻辑删除，绝不物理删除项目、工作区、Token 统计或审计记录。
- **可见性**：删除后的项目从进行中列表、已归档列表（归档管理）及详情查询中排除，不可恢复、不可进入会话；其名下工作区随父项目一并不可访问。
- **同名复用**：移除数据库约束 `uk_projects_platform_name(platform_id, name)`，同名唯一性由服务层在 `deleted = false` 范围内校验（沿用现有 `ensureUniqueName` 逻辑），允许新建与已删除项目同名的项目。
- **磁盘文件**：第一版不物理清除平台根目录下的工作区文件，避免误删代码仓库。
- **规格变更**：修订 `openspec/changes/project-archive-management` 中“暂不增加项目永久删除能力”的旧约定。

### 2. 新增 Prompt 广场

- 菜单位置：“资源广场”下新增“Prompt 广场”（`/marketplace/prompt`），与 Skill 广场平级。
- 资源形态：在线编辑的 Markdown 提示词模板，包含名称、描述、标签、适用说明和提示词正文，无需上传 ZIP。
- 版本与状态：采用与 Skill 广场一致的逻辑资源 + 不可变版本模型；审核状态 `PENDING/APPROVED/REJECTED`，发布状态 `OFFLINE/PUBLIC`，启用标记 `enabled`。
- 修改已发布的 Prompt 时生成递增新版本并重新进入待审核；旧版本快照不受影响。

### 3. 场景模板与自定义场景

- 场景模板（Scenario Template）= 名称 + 图标 + 描述 + 1 个已审核通过的 Prompt 版本 + 0~N 个已审核通过的 Skill 版本。
- 权限模型（方案 B）：普通登录用户可创建草稿并提交审核；管理员审核通过并发布后进入公共模板库，供全团队选用。复用现有 Skill 广场的权限与审计模式。
- 新建项目页同时展示：
  1. 系统内置场景卡片（`代码交付`、`AI 问答`）；
  2. 常驻的 **“自定义场景”** 卡片（手动挑选 1 个 Prompt + 0~N 个 Skill）；
  3. 后端返回的**已发布场景模板**卡片（选模板即自动预填 Prompt + Skill，当次允许微调）。
- 自定义场景与模板项目创建后统一进入云端会话工作台，不套用代码交付的 PRD → OpenSpec → 开发多阶段流水线；代码来源仍支持空白探索、Git 仓库、普通文件夹，并保留文本生成 + 多模态双模型必选约束。

### 4. 创建即克隆快照，项目内永久固化

- 新建项目选中模板（或自定义组合）提交时，后端将 Prompt 正文、模板定义及绑定的 Skill 版本清单**完整克隆**到项目自己的快照存储中。
- **源模板后续升级、下架或删除，均不影响已创建项目**；老项目始终使用创建时克隆的快照。
- 项目创建完成后，其克隆的模板/Prompt/Skill 配置在项目内**只读**，不允许中途切换或替换，确保同一项目的所有会话行为一致。
- 只有“已审核通过且已发布（`PUBLIC`）且启用”的 Prompt 与 Skill 才能被选入新项目或新模板。

## 技术方案对比与选型

- **方案 A（选定）：内置场景枚举 + 数据库场景模板，双轨并行**
  - 保留 `DELIVERY`、`QA` 枚举与交付流水线，新增 `CUSTOM("custom")`；新增 Prompt 与场景模板表，项目保存克隆快照。
  - 对现有项目初始化 Saga、会话绑定和交付流程零侵入，风险最小。
- **方案 B（否决）：全量模板化**
  - 将交付和问答也迁移为数据库模板，概念统一但需重构交付阶段引擎与枚举校验，当前阶段回归风险过高。
- **方案 C（否决）：仅加项目级 Prompt/Skill 字段**
  - 无法满足“构建模板并供团队复用”的核心诉求。

## 详细设计

### 1. 数据库迁移（Flyway V27、V28）

**V27 `project_logical_delete.sql`**
- `ALTER TABLE projects DROP CONSTRAINT uk_projects_platform_name`；
- `projects` 新增 `deleted BOOLEAN NOT NULL DEFAULT FALSE`、`deleted_at TIMESTAMP WITH TIME ZONE`、`deleted_by VARCHAR(128)`；
- 新建索引 `idx_projects_platform_deleted_archived (platform_id, deleted, archived, id)`。

**V28 `prompt_and_scenario_templates.sql`**
- `prompt_resources`：`id UUID PK`、`platform_id`、`name`、`normalized_name`、`description`、`tags_json`、`review_status`、`publication_status`、`enabled`、`current_version_id UUID`、`deleted`、`review_comment`、`reviewed_by`、`reviewed_at`、`lock_version`、`created_at`、`updated_at`；唯一约束 `(platform_id, normalized_name)`（与 Skill 一致，删除后保留名称占用）。
- `prompt_versions`：`id UUID PK`、`platform_id`、`prompt_id UUID FK`、`version INTEGER`、`content TEXT`、`lock_version`、`created_at`；唯一约束 `(prompt_id, version)`。
- `scenario_templates`：`id UUID PK`、`platform_id`、`name`、`icon`、`description`、`prompt_id UUID`、`prompt_version_id UUID`、`prompt_snapshot TEXT`、`review_status`、`publication_status`、`enabled`、`deleted`、`lock_version`、审计字段。
- `scenario_template_skills`：`id UUID PK`、`template_id UUID FK`、`skill_id UUID`、`skill_version_id UUID`、`skill_name VARCHAR(128)`、`sort_order INTEGER`。
- `projects` 扩展：`scenario_key` 允许 `'custom'`；新增 `template_id UUID NULL`（仅记录来源，运行时不回查）、`prompt_snapshot TEXT NULL`。
- `project_template_snapshots`：`id UUID PK`、`project_id UUID UNIQUE FK`、`source_template_id UUID NULL`、`template_name VARCHAR(128)`、`prompt_id UUID`、`prompt_version_id UUID`、`prompt_content TEXT`、`created_at`。
- `project_template_snapshot_skills`：`id UUID PK`、`snapshot_id UUID FK`、`skill_id UUID`、`skill_version_id UUID`、`skill_name VARCHAR(128)`、`package_object_key VARCHAR(512)`、`sort_order INTEGER`。

### 2. 后端组件边界

- **Prompt 模块（`platform/prompt`）**
  - `PromptResource` / `PromptVersion`：领域实体与状态流转（草稿/待审核 → 审核通过 → 启用/发布；同名修改生成新版本）。
  - `PromptResourceService`：CRUD、审核、启停、发布、查询“可选用 Prompt”（`APPROVED + PUBLIC + enabled + deleted=false`）。
  - `PromptController`：`/api/v1/prompts`（列表/详情/新建/更新/审核/启停/发布）。
- **场景模板模块（`platform/template`）**
  - `ScenarioTemplate` / `ScenarioTemplateSkill`：模板聚合与审核发布状态机。
  - `ScenarioTemplateService`：创建草稿时校验 Prompt/Skill 已审核；查询可选用模板时再次校验其 Prompt 与 Skill 当前处于 `PUBLIC + enabled`，否则标记为不可选或过滤。
  - `ScenarioTemplateController`：`/api/v1/scenario-templates`。
- **项目模块（`platform/project`）**
  - `ProjectScenario` 新增 `CUSTOM("custom")`。
  - `ProjectProvisionRequest` / `ProjectRequest` 新增可选字段 `templateId`、`promptId`、`skillIds`；当 `scenario == CUSTOM` 时，`promptId` 必填（选模板时若微调则以提交值为准）。
  - `ProjectTemplateSnapshotService`：在创建项目事务内读取已发布的 Prompt 版本与 Skill 版本，深拷贝写入 `project_template_snapshots` 与 `project_template_snapshot_skills`。
  - `ProjectManagementService.delete`：校验 `project.isArchived()` 为 `true`（否则返回 `PROJECT_ARCHIVE_REQUIRED`），执行 `project.markDeleted(actor.id())`，并将列表、详情、恢复、进入会话的查询统一过滤 `deleted = false`。
- **会话与工作区模块（`platform/workspace`、`platform/session`）**
  - `WorkspaceSessionPromptRenderer`：新增 `projectPrompt` 参数，按固定顺序拼装：
    1. 平台内置目录与安全规则（最高优先级，不可覆盖）；
    2. 项目克隆的 Prompt 快照（分隔符 `--- 项目场景提示词 ---`）；
    3. 用户补充提示词。
  - `WorkspaceSkillProvisioner`：在首次创建会话前，从 `NEXUM_SKILL_STORAGE_ROOT` 读取项目快照中的 Skill 包，安全解压到工作区 `.nexum/skills/<skill-name>/` 目录，供 Nexum Runtime 加载；重复重试时幂等覆盖同版本文件。
  - `NexumSessionRequest` / `HttpNexumSessionGateway`：传入项目 Prompt 快照并触发 Skill 下发。

### 3. 前端交互

- **导航与路由**：`AppSidebar.vue` 资源广场新增“Prompt 广场”；`router/index.ts` 新增 `/marketplace/prompt`。
- **Prompt 广场页（`modules/marketplace/pages/PromptMarketplacePage.vue`）**
  - 卡片列表（待审核/已审核页签、关键字搜索）、新建/编辑抽屉（Markdown 正文编辑与预览）、提交审核、管理员审核、启停与发布。
- **新建项目页（`ProjectCreatePage.vue`）**
  - 拉取已发布模板与可选 Prompt/Skill 列表；
  - 选中模板或“自定义场景”后展示两个选择器：**提示词（必选 1 个，可预览正文）**、**Skill（可选多个）**；
  - 提交时携带 `scenario: 'custom'`、`templateId`、`promptId`、`skillIds`；保持幂等键与失败重试逻辑。
- **项目归档管理**：已归档项目操作区新增“删除项目”按钮与二次确认弹窗（文案明确“逻辑删除后不可恢复，历史数据保留备查”），调用 `DELETE /projects/{id}` 并从列表移除。

### 4. 错误契约

- `PROJECT_ARCHIVE_REQUIRED`（409）：未归档项目尝试删除。
- `PROJECT_DELETED`（410/404）：访问已逻辑删除的项目或工作区，对外统一按 `NOT_FOUND` 处理。
- `PROMPT_INVALID_RESOURCE`（400）/ `PROMPT_REVIEW_REQUIRED`（409）/ `PROMPT_INVALID_STATE`（409）/ `PROMPT_NOT_FOUND`（404）：Prompt 校验与状态门禁。
- `TEMPLATE_INVALID_RESOURCE`（400）：模板引用的 Prompt/Skill 未审核通过、已下架或已删除。
- `SKILL_PROVISION_FAILED`（503）：Skill 包下发到工作区失败，项目初始化 Saga 标记为 `FAILED` 且 `retryable=true`，不绑定半初始化会话。

### 5. 交付拆分与测试策略

为保证每个变更独立可测、可合并，实施拆分为两个计划：

1. **计划一：已归档项目逻辑删除**（V27 迁移、删除前置校验反转、查询过滤、前端归档管理删除入口）。
2. **计划二：Prompt 广场与场景模板**（V28 迁移、Prompt/模板后端、快照克隆、会话提示词与 Skill 下发、前端 Prompt 广场与新建项目升级）。

测试要求：
- 后端 JUnit 5 + MockMvc：逻辑删除保留工作区与 Token 外键数据、未归档拒绝删除、同名复用、已删除项目不可恢复/进入；Prompt 与模板审核发布门禁；源模板升级/删除后项目快照不变；提示词拼装优先级与 Skill 安全解压。
- 前端 Vitest：Prompt 编辑器提交与审核交互、新建项目模板联动与必填校验、归档项目删除确认与失败反馈。
- 全量回归：`mvn -q test`、`npm run typecheck`、`npm run test:unit`、前端构建及 OpenSpec 校验。

## 自检结果

- 无“TBD/TODO”占位；模板克隆、项目内不可变、逻辑删除与同名复用语义均已唯一确定。
- 数据模型兼顾 H2/SQLite 测试库与 PostgreSQL 生产库（移除项目名数据库唯一约束，改由服务层过滤 `deleted=false` 校验，避免多行 `deleted=true` 唯一索引冲突）。
- 范围拆分为两个独立可交付计划，不包含项目物理清理、已有项目中途换绑模板或交付流水线模板化。
