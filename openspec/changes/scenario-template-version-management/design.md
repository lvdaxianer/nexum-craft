# Design

## Architecture

场景模板仍以 `scenario_templates` 作为聚合根，保存草稿和当前生命周期状态；新增不可变的版本聚合记录保存发布快照。模板版本包含 Prompt 正文和 Skill 元数据快照，项目创建继续通过项目模板快照表隔离运行时读取。

```text
scenario_templates
    ├── draft fields and review/publication/enabled state
    └── published_version

scenario_template_versions
    └── immutable template snapshot
        └── scenario_template_version_skills

project_template_snapshots
    └── source_template_id + source_template_version + resource snapshots
```

模型选择仍属于项目创建配置，不进入本次模板版本快照；模板版本只负责场景能力组合和初始化所需的 Prompt/Skill。

## State and transaction rules

草稿编辑通过允许字段更新，已发布版本只读。发布服务在一个事务内完成：校验平台和管理员权限、锁定模板、校验乐观锁、校验审核/启用状态、计算草稿摘要、创建版本及 Skill 快照、更新当前发布版本指针。唯一约束 `(template_id, version)` 和内容摘要防止并发或重试重复生成。

发布请求沿用现有 publication 路由以保持兼容；`published=false` 只执行下架，不创建版本。新版本发布后，模板当前 publication 仍由主记录表达，项目选项读取当前版本和实时启用状态。

V29 迁移先添加兼容列和新表，再对 V28 已有模板生成可追溯的初始版本；没有源模板的自定义项目快照保持模板版本为空。迁移后由集成测试验证旧数据可读、版本唯一和项目快照完整。

## Backend contracts

新增或扩展以下资源接口：

- `PUT /api/v1/scenario-templates/{id}`：更新草稿，要求 `lockVersion`。
- `DELETE /api/v1/scenario-templates/{id}?lockVersion=...`：逻辑删除。
- `GET /api/v1/scenario-templates/{id}/versions`：分页查询版本列表。
- `GET /api/v1/scenario-templates/{id}/versions/{version}`：查询只读版本详情。
- 现有 `POST /api/v1/scenario-templates/{id}/publication`：`published=true` 时按发布规则生成版本。

列表接口使用显式分页和筛选参数；错误响应使用现有统一 `errorCode/message/traceId` 结构。写接口校验平台上下文、管理员权限、资源状态和乐观锁。

## Frontend interaction

管理页使用 Element Plus 组件完成列表、表单、确认、抽屉和消息反馈。列表刷新保持原有 DOM 和数据，单项状态更新合并稳定 ID；结构变化才重新查询。发布和删除均使用确认对话框，进行中锁定对应操作，失败时保留列表和表单上下文并提供重试。

版本历史采用一个右侧 `ElDrawer` 的列表/详情两态，避免嵌套模态层。项目创建只加载 `/options`，项目详情读取已固化的版本快照摘要。

## Verification

- 后端领域测试覆盖版本递增、摘要去重、状态机、权限、租户隔离、并发冲突、重试和删除快照保留。
- Flyway 集成测试覆盖 V27 → V28 → V29 及 V28 数据回填。
- 前端测试覆盖列表刷新保留、发布确认、失败恢复、版本抽屉、项目选项过滤和无换绑入口。
- 构建、OpenSpec 严格校验、接口文档校验和 code-review-spec 审查全部通过后才可归档。
