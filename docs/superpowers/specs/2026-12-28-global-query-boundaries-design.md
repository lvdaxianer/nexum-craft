# 全局查询边界治理设计

## 目标

把平台读取接口按卡片、独立汇总、options、详情/历史四个层级拆开。列表页面只查询卡片字段；同屏必需但无法拆开的关联数据，按当前页 ID 批量查询后在内存中组装；完整正文、文件内容、运行时数据和版本快照只在用户显式打开详情或执行查看操作时加载。

## 已确认的边界

| 模块 | 卡片/列表 | 独立资源 | 惰性资源 | 当前问题 |
| --- | --- | --- | --- | --- |
| 工作区 | 工作区 ID、名称、项目、类型、分支、状态、标签、更新时间 | 可按需补充统计 | 路径、任务详情、快照、文件 | 列表 `toResponse` 逐条读 task/project |
| 会话 | 标题、状态、时间、类型、标签摘要 | 标签可按当前页批量准备 | runtime、消息、工作区上下文 | 每个 session 单独读 tag relation/tag |
| Prompt | 名称、描述、状态、版本摘要、短预览 | options | 完整 content、编辑版本 | 每个 prompt 单独读当前版本 |
| 场景模板 | 名称、描述、状态、版本摘要、技能数量、可用性 | 项目创建 options | 编辑详情、技能正文、版本历史 | 每个模板读 skill/prompt/version，并逐条检查存储 |
| Dashboard | stats、项目卡片、活动摘要 | 三类资源独立请求 | 不适用 | 项目和活动全量读取后内存分页 |
| 项目 | 项目卡片 | summary、options | detail、工作区列表 | 已完成卡片/summary/detail；本变更补 options 统一入口 |
| 资料/版本 | 资料摘要、manifest/diff 文件摘要 | 分页结果 | 资料正文、单文件 diff 内容 | 已改为数据库分页、当前页 blob 批量元数据和单文件正文惰性读取 |

## 查询规则

1. 主体列表必须由数据库执行过滤、排序和分页；服务层不得对无界结果做 `subList` 或 `slice` 作为正式分页。
2. 主体结果为空时立即返回，不触发任何项目、任务、标签、版本、blob 或对象存储关联读取。
3. 主体结果非空时收集当前页 ID，通过 `IN` 或等价批量查询读取关联数据，并建立 `Map<ID, value>`；响应 mapper 只能消费实体和 Map，不能调用 repository、对象存储或 gateway。
4. 卡片 DTO 不包含完整正文、路径、文件内容、运行时和版本快照。详情 DTO 保留完整字段，但由独立 API 在打开详情时返回。
5. 每个独立资源维护自己的 loading/error/retry 状态；详情请求必须按资源 ID 或请求序列号丢弃过期响应。
6. 所有接口继续使用统一 `code/message/data` envelope，分页继续返回 `page/pageSize/total/totalPages`，并在 controller contract tests 中锁定。

## Task 6 复查结论

项目筛选器新增独立 `/projects/options`，仅返回 `id/name/archived`，Token Usage 页面在筛选器展开时懒加载并单独维护错误与重试。组织、模型、技能、审计日志和资源广场列表本轮复查均已有数据库分页、独立 options/detail 或版本分页边界，未发现新的 N+1、无界内存分页或详情提前加载证据，因此不做无范围重构。

## Task 7 完成结论

资料 AI 搜索通过 `Specification` 将平台、项目、ACTIVE、AI 可读、关键词、分组和标签条件下推数据库，并使用有界 `PageRequest`；不再先执行 `Pageable.unpaged()` 再在内存截取。版本 manifest 先读取当前页条目，再用 `hash IN (...)` 批量读取 blob 索引元数据，空页直接返回且不触发 blob 查询；创建和释放 manifest 的 blob 引用也改为批量读取/批量保存。diff 列表只比较 hash、路径和大小，返回 `contentDeferred=true` 的文件摘要，文本/二进制探测及行差异只在 `/diff/file` 对单个路径显式读取。资料列表仍只返回摘要，资料正文由详情请求打开时读取。

## 任务顺序

1. 建立查询边界清单和扫描测试，固定当前已知问题。
2. 工作区列表/详情。
3. 会话列表/标签/运行时。
4. Prompt 和场景模板。
5. Dashboard 数据库分页。
6. 项目 options 与 Token 使用筛选器。
7. 资料、manifest 和 diff。
8. 全链路回归、REST 文档和最终扫描。

## 验证矩阵

- 后端：空页、1 条、多条、跨平台关联、查询次数固定、分页边界、详情字段隔离。
- 前端：列表首屏、独立资源失败、局部重试、打开详情才请求、快速切换丢弃过期响应、空态和窄屏交互。
- 全局：`cd backend && mvn -q test`；`cd frontend && npm run test:unit && npm run typecheck && npm run build`；`openspec validate global-query-boundaries --strict`。

## 风险与回滚

- 若卡片字段变轻导致编辑器缺字段，编辑器打开时通过 detail 补齐，不把正文恢复到列表。
- 若批量关联缺少平台/owner 条件，先由 query-count 和跨平台测试阻断，再修 repository scope。
- 每个模块独立任务、独立提交并合并到 `develop`，单模块回归可单独回滚，不需要回滚全部治理结果。
