# Tasks

## 1. 个人 Skill 资源与库

- [x] 1.1 在 Skill 领域和 Flyway 迁移中增加个人资源范围、ownerId、用户公共 Skill 绑定与唯一约束；补充领域/迁移 RED 测试。
- [x] 1.2 扩展 Skill 上传服务，复用现有 ZIP 批量校验和对象补偿策略；个人上传直接可用，公共上传仍保持待审核；补充服务层 RED/GREEN 测试。
- [x] 1.3 增加个人 Skill 查询、上传、加入和移除 Controller/API 契约，完成认证、平台隔离、审计和稳定错误；更新 `apis/skill-marketplace.md`。

## 2. Session 个人 Skill 同步

- [x] 2.1 增加个人 Skill 集合快照、稳定指纹和 Session 最近同步指纹迁移；补充顺序无关、版本变化和空集合测试。
- [x] 2.2 增加个人 Skill 工作区物化与安全清理，隔离 `.nexum/skills/personal/` 和项目模板目录；补充路径穿越、旧残留和失败补偿测试。
- [x] 2.3 扩展 Runtime Gateway 与 HTTP 契约，支持 personal 来源批量 replace；补充只替换个人来源、空集合、超时和稳定错误测试。
- [x] 2.4 增加 `POST /api/v1/sessions/{id}/personal-skills/sync`，实现指纹短路、并发保护、成功后确认和失败重试；更新 `apis/session-management.md` 与相关 Controller 测试。

## 3. 前端个人 Skill 与会话入口

- [ ] 3.1 在 Skill 广场增加“我的 Skill”列表、个人上传、加入/移除公共 Skill 和版本/同步标识；覆盖加载、空态、失败、重复点击和权限反馈。
- [ ] 3.2 在快速会话进入流程中先调用个人 Skill 同步接口，再创建 ChatSurface adapter；同步失败保留会话上下文并提供重试。
- [ ] 3.3 补充中英文文案、前端 API/store/component 测试和必要的慢请求交互测试。

## 4. 集成与质量门禁

- [ ] 4.1 运行后端个人 Skill、Session、Runtime Gateway 和 Controller 定向测试；运行前端定向测试、类型检查和生产构建。
- [ ] 4.2 执行 OpenSpec 严格校验、API 文档覆盖、代码审查、后端可靠性、前端交互、日志边界和项目卫生检查。
- [ ] 4.3 完成 per-task audit，验证免审核上传、用户隔离、指纹短路、个人来源清理、模板 Skill 保留、失败重试和现有广场回归。

## Workflow follow-up

- 每个任务通过 RED/GREEN、broader verification、review 和 per-task audit 后立即标记并提交，再合并回 `develop`。
- 所有任务完成后执行最终审计并归档 `personal-skill-session-sync` OpenSpec change。
