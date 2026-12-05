# Tasks

## 1. 后端 ZIP 检查与元数据解析

- [x] 1.1 为 `SkillPackageValidator` 增加扁平 ZIP、单顶层目录 ZIP、多顶层目录、混入顶层文件、包名提取和 `description` 提取的失败测试，并确认测试在当前实现下按预期失败
- [x] 1.2 实现有界 ZIP inspection 结果、扁平/单目录布局识别和 frontmatter `description` 提取，保持现有路径、重复条目、条目数、压缩大小和解压大小限制，并通过 validator 测试
- [x] 1.3 更新上传服务和 Controller，使请求只接收 `file`，使用 inspection 结果生成名称、描述和空标签；补充服务回滚、同名替换和 Controller 契约测试并通过
- [x] 1.4 更新 `apis/skill-marketplace.md` 和后端 README 的上传契约、包结构、限制和 curl 示例，并用文档自检确保字段与 Controller 一致

## 2. 前端上传组件与 API 契约

- [x] 2.1 为上传弹窗增加只选择 ZIP、单文件限制、提交 loading、失败保留和重试的组件测试，并确认原生输入/旧元数据字段断言失败
- [x] 2.2 使用 Element Plus `ElUpload` 替换原生文件输入，移除名称/描述/标签字段，收敛 `SkillUploadInput` 与 FormData 为 `{ file }`，并通过前端组件测试和类型检查
- [x] 2.3 更新前端 README 与界面提示，说明包名和 `SKILL.md` 描述自动提取；通过前端构建并确认页面只暴露组件库上传入口

## 3. 集成验证

- [x] 3.1 执行后端全量测试、前端全量单测和构建，确认无回归
- [x] 3.2 使用真实 HTTP 接口验证扁平 ZIP、单目录 ZIP、非法多目录 ZIP 和同名覆盖规则，确认数据库、Dinghai local 文件和审核初始状态一致
- [x] 3.3 完成代码审查、OpenSpec 严格校验和最终需求审计，确认工作区、文档、测试和归档材料一致

## Workflow follow-up

- 通过所有实现与审计门禁后，归档 `skill-upload-package-metadata` change。
- 归档前将 delta spec 同步到 `openspec/specs/platform/skill-marketplace/spec.md`，并验证归档结果。
