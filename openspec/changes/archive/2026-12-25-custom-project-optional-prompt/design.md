# Design

## Context

项目创建 API 已经把场景模板、自定义 Prompt/Skill 和 Git 仓库作为独立字段传输，但 `ProjectTemplateSnapshotService` 仍把自定义 Prompt 当成硬性前置条件。前端 `ProjectCreatePage` 也把 `promptId` 参与了 CUSTOM 的提交条件，因此“自定义 + Git + 无 Prompt”在界面和服务端都会被拦截。

模板版本本身始终包含 Prompt，项目快照当前的 Prompt 字段和数据库列却是非空约束。为了支持 Skill-only 自定义组合，快照需要表达“有 Skill、没有 Prompt”；为了支持完全无能力组合，创建逻辑可以不生成空快照。现有 `WorkspaceSessionPromptRenderer` 已经把空项目 Prompt 规范化为不追加片段，因此会话层只需继续传递 `null`。

## Goals / Non-Goals

**Goals:**

- 让自定义组合中的 Prompt 成为真正可选字段。
- 保持场景模板必须拥有 Prompt 的约束。
- 保持 Git 来源、分支、多仓库和幂等初始化行为不变。
- 支持无 Prompt、无 Skill，以及无 Prompt 但有 Skill 的项目会话。
- 让数据库快照和 API 文档与新的可选语义一致。

**Non-Goals:**

- 不改变场景模板的 Prompt 结构或发布流程。
- 不移除平台内置工作区 Prompt。
- 不改变 Prompt/Skill 的审核、启用、公开状态校验。
- 不新增项目类型、Git provider 或 Runtime API。

## Decisions

### 1. 保留模板模式和自定义模式的互斥边界

能力选择组件继续使用现有的 template/custom 模式。模板模式必须选择有效模板，由模板提供 Prompt；自定义模式把 Prompt 选择器改为可选。前端只负责可用性提示，后端仍是最终校验边界。

备选方案是删除模板模式，统一让用户手动选择 Prompt，但这会破坏现有模板快照和产品语义，因此不采用。

### 2. 让项目快照显式支持空 Prompt

新增数据库迁移将 `project_template_snapshots.prompt_id`、`prompt_version_id`、`prompt_content` 改为可空；JPA 快照实体允许三者同时为空，但拒绝只填写其中一部分。自定义组合有 Prompt 时保持原有 Prompt 快照；只有 Skill 时生成不含 Prompt 的快照；两者都没有时不生成空快照。

备选方案是禁止 Skill-only 组合并在无 Prompt 时完全跳过快照，虽然不需要迁移，但会让现有“Skill 可选多选”的界面产生不一致，故不采用。

### 3. 会话层继续依赖内置 Prompt 渲染器

`ProjectTemplateSessionProvisioner` 在没有快照或快照没有 Prompt 时返回 `null` 项目 Prompt。现有渲染器会保留平台内置工作区规则，只在项目 Prompt 非空时追加项目片段；因此不新增 Runtime 分支，也不把空字符串发送为项目 Prompt。

### 4. 以 API、前端和测试共同锁定契约

更新项目管理 API 文档，明确 `promptId` 在自定义模式下可省略、模板模式由模板提供 Prompt；增加前端提交测试、后端 HTTP 创建测试、快照服务测试和会话 Prompt 测试，覆盖 Git 与无 Prompt 的组合。

## Risks / Trade-offs

- [Risk] 老版本应用在新迁移后仍认为 Prompt 列非空 → 迁移只放宽约束，不删除旧数据；部署顺序保持先应用兼容、后启用新前端。
- [Risk] 旧代码读取快照 Prompt 时假设非空 → 通过实体构造校验、服务测试和会话渲染测试保证空值只走内置 Prompt 路径。
- [Risk] 前端放宽后仍有其他入口拒绝无 Prompt → 同时覆盖 create 与 provision API，并以接口测试验证真实链路。

## Migration Plan

1. 发布数据库兼容迁移，放宽三个 Prompt 快照列的非空约束。
2. 发布后端可选 Prompt 校验和快照逻辑。
3. 发布前端可选 Prompt 交互及 API 文档。
4. 回滚代码时仍可读取已有快照；若需回滚数据库，不允许在已存在空 Prompt 快照时重新加回非空约束，应先清理或迁移这些快照。
