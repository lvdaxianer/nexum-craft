# Tasks

## Task 1: OpenSpec、V28 迁移与 Prompt 领域模型

- [x] **T1** **Prompt 模型与 V28 迁移**：模块 agent `prompt-template-domain` 负责本 change 的 proposal/spec/design/tasks、V28 迁移、Prompt 资源/版本实体与仓储；不得实现 REST 服务、场景模板服务、项目中途换绑或前端；依赖 V27 已归档并合入 `develop`；聚焦验证为 Prompt 领域失败/通过测试，broader 验证为 `mvn -q -f backend/pom.xml -DskipTests compile`、Flyway V1→V28 和 OpenSpec 严格校验。

  执行方式：主 agent 直接执行。任务同时创建迁移、共享平台实体引用、Prompt JPA 实体和仓储接口，编译与迁移边界高度耦合，不具备安全的并行写集。

  Per-task audit：通过。RED 为 `PromptResource` 与 `PromptDomainException` 缺失；GREEN 为 `PromptResourceTest` 2/2。Flyway 独立数据库按 V1→V28 顺序通过，迁移断言与 UUID 表检查已同步到 V28；`mvn -q -DskipTests compile` 和 `git diff --check` 通过。T1 未实现 REST、场景模板服务或项目中途换绑。

## Task 2: Prompt 广场后端服务与 REST API

- [x] **T2** **Prompt CRUD 与审核发布**：模块 agent `prompt-marketplace-service` 负责 Prompt 服务、错误码、Controller、契约测试；不得实现模板绑定、项目换绑或前端；依赖 T1；聚焦验证为 `PromptControllerTest`，broader 验证为后端项目相关测试、API 文档和 OpenSpec 校验。

  执行方式：主 agent 直接执行。Controller、全局异常映射和鉴权配置是共享入口，且需要与 T1 的 Prompt 聚合及现有平台权限模型同步修改，拆分写集会增加接口契约漂移风险。

  Per-task audit：通过。RED 为 `PromptResourceService`、请求/响应 DTO 缺失导致 `PromptControllerTest` 编译失败；GREEN 为 `PromptControllerTest` 4/4。综合验证 `PromptControllerTest`、`PromptResourceTest`、`IdentityOrganizationMigrationTest`、`mvn -q -DskipTests compile` 和 `git diff --check` 通过。已实现创建/编辑、审核、启停、公开发布与新建项目可选用查询；T2 未实现模板绑定、项目换绑或前端。

## Task 3: 场景模板后端服务与 REST API

- [x] **T3** **场景模板聚合与可用性**：模块 agent `scenario-template-service` 负责模板实体、Skill/Prompt 资源门禁、Controller 和契约测试；不得实现 CUSTOM 项目初始化；依赖 T2；聚焦验证为 `ScenarioTemplateControllerTest`，broader 验证为后端项目相关测试和 OpenSpec 校验。

  执行方式：主 agent 直接执行。场景模板聚合同时读取 Prompt、Skill 逻辑资源及不可变版本，且需要共享错误映射、鉴权配置和 V28 表结构，拆分写集会破坏快照门禁的一致性。

  Per-task audit：通过。RED 为模板服务、DTO、异常和错误码缺失导致 `ScenarioTemplateControllerTest` 编译失败；GREEN 为 `ScenarioTemplateControllerTest` 4/4。综合验证场景模板、Prompt、Prompt 领域、迁移测试及 `mvn -q -DskipTests compile`、`git diff --check` 通过，Flyway 按 V1→V28 顺序通过。模板创建仅接受已审核/启用/公开 Prompt 与 Skill，并固化版本与对象 Key；T3 未实现 CUSTOM 项目初始化或已有项目中途换绑。

## Task 4: 项目克隆快照与 CUSTOM 场景初始化

- [x] **T4** **项目快照固化**：模块 agent `project-template-snapshot` 负责 CUSTOM 枚举、请求扩展、快照实体/服务和项目初始化测试；不得实现已有项目中途换绑；依赖 T2/T3；聚焦验证为 `ProjectControllerTest`，broader 验证为后端项目测试和迁移校验。

  执行方式：主 agent 直接执行。项目创建事务、幂等指纹、项目配置实体和新建项目入口共同写入快照，必须在同一写集内保持原有 QA/DELIVERY 初始化行为；不拆分中途换绑能力。

  Per-task audit：通过。RED 为 `CUSTOM` 枚举与快照服务不存在/数据库约束不允许 CUSTOM；GREEN 为 `ProjectControllerTest` 全量通过，其中覆盖缺少 Prompt 拒绝、Prompt/Skill 版本与对象 Key 深拷贝、源 Prompt 修改后项目快照不变。迁移测试、编译和 `git diff --check` 通过，V27→V28 顺序保持。T4 仅支持创建时选择并固化快照，未实现已有项目中途换绑。

## Task 5: 会话提示词拼装与工作区 Skill 下发

- [x] **T5** **会话渲染与安全下发**：模块 agent `session-prompt-skill-provision` 负责提示词优先级、快照 Skill 解压和失败测试；不得修改源模板绑定语义；依赖 T4；聚焦验证为渲染器与 Skill 下发测试，broader 验证为项目初始化回归。

  执行方式：主 agent 直接执行。渲染器、Runtime 请求对象、项目初始化 Saga 和工作区文件下发互相耦合，需在同一写集内保持旧会话兼容和失败可重试。

  Per-task audit：通过。RED 为三参数渲染重载、`projectPrompt` 响应字段、`WorkspaceSkillProvisioner` 与 `SKILL_PROVISION_FAILED` 缺失；GREEN 为渲染器与安全解压测试通过。综合验证项目控制器、HTTP Runtime Gateway、会话桥接测试、编译和 `git diff --check` 通过。项目快照按内置规则→项目 Prompt→用户补充拼装，Skill ZIP 路径穿越被拒绝；未改变源模板绑定或增加中途换绑。

## Task 6: 前端 Prompt 广场页面与导航

- [x] **T6** **Prompt 广场交互**：模块 agent `prompt-marketplace-frontend` 负责类型、API、Store、编辑抽屉、页面、导航和 Vitest；不得实现项目中途换绑；依赖 T2；聚焦验证为 Prompt 页面测试，broader 验证为前端类型检查和单测。

  执行方式：主 agent 直接执行。Prompt 类型/API/Store 与页面抽屉、卡片及路由导航共同构成单一前端写集，拆分会造成接口与交互契约漂移；未触及项目创建或既有项目换绑。

  Per-task audit：通过。RED 为 `PromptMarketplacePage.vue`、Prompt 类型/API/Store 缺失导致页面测试导入失败；GREEN 为 Prompt 页面测试 2/2。综合验证前端 `vue-tsc --noEmit`、既有市场/导航测试 24/24 和 `git diff --check` 通过。页面支持创建、编辑、审核、启停、发布状态展示及审核状态筛选；未实现项目中途换绑。

## Task 7: 前端新建项目页支持模板与自定义场景组合

- [x] **T7** **项目能力选择器**：模块 agent `project-template-frontend` 负责模板/Prompt/Skill 选项加载、能力选择器和 CUSTOM 提交字段；不得实现既有项目换绑；依赖 T3/T4/T6；聚焦验证为 ProjectCreatePage 测试，broader 验证为前端类型检查和单测。

  执行方式：主 agent 直接执行。项目新建页、选项 API 与能力选择器共享创建字段契约，必须在同一写集内保证模板选择自动填充 Prompt/Skill、CUSTOM 提交和现有场景兼容；未触及项目详情或已有项目更新入口。

  Per-task audit：通过。RED 为 `template-api` 与 CUSTOM 选择器不存在导致 `ProjectCreatePage` 测试导入失败；GREEN 为项目创建测试 5/5，覆盖模板/Prompt/Skill 选项加载、Element Plus 选择器交互和 `templateId/promptId/skillIds` 提交。综合验证 `vue-tsc --noEmit`、Prompt 页面/项目创建/既有市场回归 28/28 和 `git diff --check` 通过。组件库核验：能力选择复用 Element Plus `ElForm`、`ElFormItem`、`ElSelect`、`ElOption`、`ElAlert`、`ElSkeleton`、`ElButton`；仅保留业务级组合组件，不自定义基础交互控件。T7 未实现既有项目中途换绑。

## Task 8: API 文档、全量回归与 OpenSpec 校验

- [x] **T8** **交付回归**：模块 agent `prompt-template-verification` 负责 API 文档、全量后端/前端验证、OpenSpec 严格校验和本 tasks 审计；不得引入计划外行为；依赖 T1–T7；聚焦验证为全量测试、构建和 OpenSpec 校验。

  执行方式：主 agent 直接执行。接口文档、全量回归、OpenSpec 校验和任务审计需要统一核对最终合并状态；未增加项目中途换绑功能。

  Per-task audit：通过。先补充“场景模板可不绑定 Skill”的 RED 契约测试，修正请求校验与服务门禁后 GREEN；该行为符合设计中模板 0~N Skill 与 CUSTOM 0~N Skill 约定。新增 `apis/prompt-marketplace.md`，更新 `apis/project-management.md`，文档说明 REST 路由、状态流转、错误码、幂等键和项目快照不可变边界。后端全量 `mvn -q -f backend/pom.xml test` 通过，报告 85 个测试文件/285 个测试且失败与错误均为 0；前端 `vue-tsc --noEmit`、`npm run test:unit`（53/199）和 `npm run build` 通过；`openspec validate prompt-scenario-templates --strict` 通过。构建仅有既有大 chunk warning，未改变计划范围。
