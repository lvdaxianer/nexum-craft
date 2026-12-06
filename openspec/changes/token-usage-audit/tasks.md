# Tasks

## 1. Runtime 与身份上下文基础

- [x] 1.1 将前端与 `nexum-runtime` 的 `nexum-ai` 升级到 `0.2.0-beta.0`，实现 `run.usage` Token Plugin Hook、受控激活和 Session `extensionContext` 注入；验证前端/Runtime 类型检查、Runtime 单测和现有 Session Gateway/Delivery Bridge 测试通过

## 2. Token 用量明细与内部接收

- [x] 2.1 新增 Token 用量数据库迁移、幂等明细实体/仓储/服务和 Runtime-to-Spring 内部接收 Controller；验证重复事件只落一条、非法上下文被拒绝、缺失 Token 字段可保存，并完成 `apis/audit.md` 的接收接口文档

## 3. 统计查询 API

- [x] 3.1 提供认证的 Token Usage 聚合 API，支持天/月/年、项目/用户/工作区筛选、分页项目排行和当前用户汇总；验证 Asia/Shanghai 时间边界、平台隔离、未认证访问、空结果和排序

## 4. 审计 Token 排行榜页面

- [x] 4.1 在「审计记录」下新增「Token 排行榜」路由、API/store 和页面，支持日/月/年切换、项目筛选、项目排行及当前用户消耗卡片，并覆盖 loading/refresh/empty/error/窄屏状态；验证 Vue 单测、类型检查和构建

## 5. 集成验证与收口

- [ ] 5.1 在 task worktree 完成 OpenSpec 验证、前后端相关测试、Runtime 测试、前端构建、工作区卫生和全量 diff 审计；验证所有任务与验收标准完成且 `develop` 合并后保持干净

## Workflow follow-up

- 当前变更跨 Runtime、Spring Boot 和 Vue，模块共享身份与 API 契约；主 agent 直接执行，不并行派发实现 agent，避免跨模块契约和共享文件冲突。
- 每个实现任务在自己的 `features/✅CHG-057-T1...` 任务 worktree 中完成 RED/GREEN、审查、提交，再合并回 `develop`。
- 全部任务通过最终审计后归档 `token-usage-audit` OpenSpec change。
