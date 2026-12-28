# Proposal

## Why

当前多个业务列表仍在列表循环中逐条读取项目、任务、标签、版本、对象存储元数据或完整正文，页面数据量增长后会形成 N+1 查询、内存全量分页和不必要的远程调用。项目页已经验证了“卡片接口、独立汇总接口、详情惰性加载、当前页关联数据批量查询后内存组装”的边界模式，现在需要把同一原则推广到全仓库，避免同类性能和可演进性问题继续扩散。

## What Changes

- 将列表响应按卡片字段收窄；模型、模板、仓库配置、完整正文、文件内容和运行时数据只在详情或用户显式操作时加载。
- 对不可拆分的关联数据按当前页资源 ID 批量查询，在服务内按 ID 建立 Map 后组装响应；列表映射循环不得执行数据库或远程存储读取。
- 将 Dashboard、资料搜索、版本 manifest/diff 等内存全量分页改为数据库分页或明确受界限的查询。
- 将卡片列表、独立统计、详情、编辑选项和版本历史拆成可独立加载、独立失败和独立重试的接口/前端状态。
- 为工作区、会话、提示词/场景模板、Dashboard 与版本资料边界补充可测试的查询契约和 query-count 回归测试。
- 保持已有项目查询边界契约，同时将项目选项读取从项目卡片列表中隔离，供 Token 使用等筛选器惰性加载。

## Capabilities

### New Capabilities

- `platform/workspace-query-boundaries`: 工作区卡片列表的批量关联组装、独立统计和详情惰性读取。
- `platform/session-query-boundaries`: 会话列表的批量标签组装和运行时/消息详情惰性读取。
- `platform/prompt-scenario-query-boundaries`: 提示词与场景模板卡片、编辑选项和完整内容的分层读取。
- `platform/dashboard-query-boundaries`: Dashboard 卡片、活动和统计的独立接口与数据库分页边界。
- `platform/workspace-version-query-boundaries`: 资料搜索、版本 manifest 和 diff 的分页及批量对象读取边界。

### Modified Capabilities

- `platform/project-query-boundaries`: 项目卡片、汇总和详情边界扩展到项目选项读取，并统一空页、独立失败和批量组装要求。

## Impact

后端主要影响 `WorkspaceManagementService`、`ConversationSessionService`、`PromptResourceService`、`ScenarioTemplateService`、`DashboardQueryService`、`ProjectMaterialService`、`WorkspaceVersionManifestStore` 和 `WorkspaceDiffService` 及其 repositories/controllers。前端影响工作区列表、会话列表、提示词/场景模板管理、Dashboard、Token 使用筛选器及对应 stores/API。将新增或调整列表卡片、汇总、详情和 options 路由契约，并同步 REST API 文档、真实 transport、mock transport、服务测试和前端交互测试；不改变已有写接口的业务语义。
