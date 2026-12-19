# Tasks

## 1. 多 Skill ZIP 批量上传

- [x] 1.1 在 `SkillPackageValidatorTest` 增加多顶层目录、缺失 `SKILL.md`、顶层文件、重复路径/名称和条目保留的测试；定向测试通过
- [x] 1.2 将 inspection 模型扩展为可表达多个独立 Skill，完成单次有界 ZIP 扫描、路径安全校验、描述提取和每个 Skill 的独立 ZIP 重打包；原有扁平包/单目录包与多目录测试均通过
- [x] 1.3 在 `SkillResourceUploadServiceTest` 增加三资源成功、独立对象 Key/版本、非法批次原子回滚、对象存储失败清理和同批次名称冲突测试；定向测试通过
- [x] 1.4 实现批量上传服务，统一复用单 Skill 上传规则，完成对象存储补偿删除、事务元数据持久化、审核初始状态和重复版本校验；定向测试通过且失败批次无可见资源/对象
- [x] 1.5 更新 `SkillController` 的上传响应为 `{ skills: [...] }`，为每个资源记录成功审计，并补充 Controller 契约测试和 `apis/skill-marketplace.md` 的多目录 ZIP、批量响应、鉴权、错误与 curl 文档；定向测试通过

## 2. 工作区 Coding 后端

- [x] 2.1 在 `CodingWorkspaceControllerTest` 增加完整工作区文件树、普通 `git/` 可见、`.git/` 隐藏、二进制标识、文件保存、文件删除、目录递归删除和安全拒绝测试；定向测试通过
- [x] 2.2 扩展 Coding 文件响应和列表逻辑，按工作区根目录安全遍历并返回嵌套路径、`binary` 标识与可编辑文本内容；定向测试通过
- [x] 2.3 实现安全保存和 `DELETE /api/v1/workspaces/{id}/files/{fileId}`，使用服务端相对路径 ID、根目录/符号链接校验、递归删除、同步 outbox 和审计；定向测试通过
- [x] 2.4 更新 `apis/workspace-management.md`，记录完整工作区文件树、保存/删除请求、`binary` 字段、`.git/` 规则、路径边界、权限和错误响应；路由与 Controller 映射一致

## 3. 工作区资料上传后端契约

- [x] 3.1 审核 `WorkspaceMaterialService` 与 Controller 的任意 MIME/扩展名、`references/raw/` 固定边界、同名和重试行为，补齐 TXT/PDF/图片/ZIP 等任意文件类型测试；定向测试通过且无需求文档转换调用
- [x] 3.2 已确认现有实现没有扩展名限制或需求文档转换耦合，无需生产代码改造；原子写入、路径安全、同步和审计行为保持不变，资料上传文档已同步

## 4. 集成与质量门禁

- [x] 4.1 运行后端全量测试 `./mvnw test`，并检查新增 API 文档覆盖、异常映射、对象存储失败清理和工作区路径边界；`481` 个测试通过
- [x] 4.2 执行 OpenSpec 严格校验、代码审查规范、后端可靠性、日志边界和项目卫生检查；严格校验通过，无新增未解释告警
- [x] 4.3 完成 per-task audit，核对多 Skill ZIP、批量原子性、任意资料上传、完整工作区、普通 `git/`、隐藏 `.git/`、Monaco 所需字段、保存、递归删除和安全边界；全部实现任务已完成

## Workflow follow-up

- 在任务审查、验证和提交门禁通过后，按项目提交规范创建原子提交并合并回已确认的 `develop` 集成分支。
- 完成 OpenSpec 归档并验证主规格同步结果。
