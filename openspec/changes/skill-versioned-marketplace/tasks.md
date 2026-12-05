# Tasks

## 1. 不可变版本持久化

- [x] 1.1 新增 `skill_resource_versions` 表、版本实体与仓储，迁移既有资源为 v1；通过 Skill 持久化测试验证历史对象、版本号和审核字段独立保存。

## 2. 后端版本业务与接口

- [x] 2.1 将上传、同名处理、重复 SHA、审核、当前版本切换、版本列表、精确下载和删除改为版本感知；通过服务测试与 Controller contract 测试验证旧版本隔离、审核门禁和兼容下载。

## 3. 前端版本交互

- [x] 3.1 在类型、API、Pinia store 和 Skill 广场中增加版本历史、审核状态、精确下载和显式当前版本切换；通过 marketplace 单测、类型检查和页面测试验证两个 Tab、单 ZIP 上传和异步操作状态。

## 4. 文档与规格

- [x] 4.1 更新 Skill REST API 文档、OpenSpec 任务状态和实现计划；通过 `openspec validate --all --strict` 验证规格、任务和路由覆盖。

## 5. 全量验证

- [x] 5.1 运行后端测试、前端单测/类型检查/构建、OpenSpec 校验并完成代码审查与 per-task audit；所有检查通过后才合并到 `develop`。

## Workflow follow-up

- Merge completed task branches into `develop`, restore the pre-existing local `backend/runtime/` stash, push `develop`, and remove only the merged task worktree and branch after the closure gate passes.
- Archive `skill-versioned-marketplace` after verification.
