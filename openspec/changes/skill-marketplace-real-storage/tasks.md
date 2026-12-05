# Tasks

## 1. Skill 后端领域与文件存储

- [x] 1.1 验证并接入 Dinghai File Storage 1.0.0 的 core/local/Spring Boot starter，补齐 dev/test local 配置、隔离的存储目录和占位密钥；验证后端启动上下文能创建 `FileStorage` Bean，且缺少必需安全配置时不会静默使用生产默认值
- [x] 1.2 先编写 Skill 领域与服务 RED 测试，覆盖新建资源初始状态、ZIP/`SKILL.md` 校验、规范化名称、已启用同名冲突、未启用覆盖重置审核状态、审核状态门禁、停用自动下架、删除前置条件和乐观锁冲突；验证测试在实现前因缺少 Skill 行为失败
- [x] 1.3 新增 Skill Flyway migration、实体、枚举、值对象和平台范围 repository；验证 H2/PostgreSQL schema 校验通过，平台隔离、规范化名称唯一约束和版本字段存在
- [x] 1.4 实现 Dinghai 文件适配、Skill 包安全校验和 Skill 管理服务，保证文件写入失败或数据库失败时旧资源不被破坏；验证 1.2 的服务测试转绿，并覆盖对象 Key 不包含用户路径、文件大小/条目限制和摘要元数据
- [x] 1.5 先为 Skill Controller 编写 MockMvc RED 契约测试，覆盖分页筛选、multipart 上传、内容读取、审核、启停、发布/下架、删除、鉴权、权限、冲突和统一错误响应；验证测试在 Controller 实现前失败
- [ ] 1.6 实现 `/api/v1/skills` REST Controller/DTO，接入认证、权限、审计、traceId 和稳定错误码；验证 Skill Controller 契约测试、跨平台访问测试和迁移上下文测试通过
- [ ] 1.7 更新 `apis/skill-marketplace.md`，覆盖每个 Skill Controller 路由的请求 multipart 字段、分页、鉴权、幂等/版本约定、成功/失败响应和 curl 示例；验证文档端点覆盖表与 Controller 路由逐一对应

## 2. Skill 广场前端真实接口

- [ ] 2.1 先为 Skill API adapter、store 和双 Tab 页面编写 RED 测试，覆盖待审核/已审核分页加载、FormData 上传、审核通过/驳回、启停、发布/下架、同名冲突、删除确认和失败恢复；验证测试在真实 Skill API adapter/store 实现前失败
- [ ] 2.2 扩展 HTTP transport 以支持 `FormData`，新增 Skill API adapter 和 DTO 映射；验证 multipart 请求不手动覆盖 boundary、Bearer/Cookie/401 刷新仍生效，API adapter 测试通过
- [ ] 2.3 重构 `marketplace.store.ts` 和 `SkillMarketplacePage.vue`，移除 Skill seed、项目选择、项目引用和本地 delay，改为真实 API 驱动的 `待审核`/`已审核` 双 Tab；验证页面测试覆盖空态、加载态、权限拒绝、审核状态和错误重试
- [ ] 2.4 增加上传/审核/删除交互组件和确认反馈，确保成功后才关闭弹层或移除列表项，失败时保留输入并允许重试；验证慢请求、重复点击、键盘关闭确认层和移动窄屏下的组件测试通过

## 3. 集成与交付验证

- [ ] 3.1 同步 `.env.example`、后端/前端 README 和必要的配置说明，说明 Dinghai local 根目录、开发/测试隔离、Skill 包格式和回滚方式；验证示例配置只包含占位符且文档命令可执行
- [ ] 3.2 运行 Skill 后端 focused test、前端 marketplace focused test、全量后端 Maven、前端 typecheck/unit/build，并修复失败；验证所有命令记录在交付证据中
- [ ] 3.3 启动真实 HTTP 前后端，执行浏览器联调：上传 → 待审核 → 通过 → 启用 → 发布 → 下架 → 停用 → 删除，以及未启用同名覆盖和已启用同名冲突；验证页面刷新后状态来自数据库和 Dinghai local 文件，而非内存 seed
- [ ] 3.4 进行 OpenSpec/实现一致性审计、代码评审、项目卫生检查和最终回归；验证 `openspec validate skill-marketplace-real-storage --strict`、API 文档覆盖、无泄漏/构建产物和任务清单状态全部通过

## Implementation boundary and dispatch plan

- Module-oriented agent name: Skill Marketplace Backend Agent。
- Owned responsibility for current task branch: Dinghai dependency/configuration、`backend/src/main/java/com/nexumcraft/platform/skill/**`、Skill migration、后端测试和 `apis/skill-marketplace.md`。
- Out of scope for current task branch: 前端 marketplace 页面、项目引用、Agent/Nexum 运行时 Skill 注入、MinIO/RustFS/OSS/OBS。
- Integration branch: `develop`。
- Focused verification: Skill domain/service/controller tests and migration context tests。
- Broader verification: `mvn test -q` and REST API documentation coverage check。
- Direct execution fallback: 当前任务共享 backend `pom.xml`、Flyway、security 和 API 文档边界，且需要主代理在每个门禁检查跨模块契约；不并行派发重叠实现代理。

## Workflow follow-up

- 每个 OpenSpec task 通过 RED/GREEN、领域门禁、per-task audit 后单独提交并合并回 `develop`。
- 完成全部任务后执行最终审计、`openspec validate --strict`、归档 change，并验证 `develop` 包含所有合并结果。
