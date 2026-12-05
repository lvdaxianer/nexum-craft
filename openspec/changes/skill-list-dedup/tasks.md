# Tasks

## 1. 后端逻辑 Skill 聚合列表

- [ ] 1.1 先为已审核和待审核代表版本查询补充失败测试，覆盖同一逻辑 Skill 多版本只返回一条、待审核选择最大版本号、分页 `total` 按逻辑 Skill 计数；运行对应 Maven 定向测试确认 RED。
- [ ] 1.2 增加按当前版本和最新待审核版本筛选的有界仓储查询，并在 Skill 列表服务按审核 Tab 选择查询；运行 Skill 服务、仓储和 Controller contract 测试确认 GREEN。

## 2. 前端去重保护与页面验证

- [ ] 2.1 为 Pinia Store 增加按逻辑 Skill ID 的列表去重与代表版本选择，保持版本历史和版本操作入口不变；为重复 API 响应补充 Store 测试。
- [ ] 2.2 补充 Skill 广场页面测试，验证已审核/待审核各只渲染一张逻辑 Skill 卡片且卡片显示正确版本；运行 marketplace 单测和类型检查。

## 3. 契约与交付验证

- [ ] 3.1 更新 Skill REST API 文档和 OpenSpec 任务状态，明确列表按逻辑 Skill 聚合、各 Tab 代表版本规则；运行 `openspec validate --all --strict`。
- [ ] 3.2 完成代码审查、全量后端测试、前端单测/类型检查/构建和 `git diff --check`；通过后提交、合并到 `develop`、推送并清理本次任务 worktree 与分支。

## Workflow follow-up

- 归档 `skill-list-dedup` OpenSpec 变更，并确认主规格已同步。
- 保留用户已有的未跟踪 `backend/runtime/`，不纳入提交。
