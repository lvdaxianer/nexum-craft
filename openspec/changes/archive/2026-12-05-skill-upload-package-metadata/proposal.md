# Proposal

## Why

当前 Skill 上传要求管理员手工填写名称、描述和标签，并且只接受根目录直接包含 `SKILL.md` 的 ZIP。实际 Skill 包通常来自带有唯一顶层目录的标准压缩包，现有入口既增加了重复录入，也会错误拒绝合法包结构。

## What Changes

- **BREAKING** 将上传接口和前端表单收敛为只接收一个 ZIP 文件。
- 支持根目录直接包含 `SKILL.md` 的扁平 ZIP，以及只包含一个顶层目录且目录内包含 `SKILL.md` 的 ZIP。
- 从扁平 ZIP 文件名或唯一顶层目录名生成 Skill 名称。
- 从 `SKILL.md` frontmatter 的 `description` 字段生成 Skill 描述。
- 去掉手工标签输入；新上传资源的标签保持为空数组。
- 使用 Element Plus 上传组件替换原生文件输入，并保留上传中的 loading、错误和重试状态。
- 保留现有包大小、路径安全、同名替换、审核和文件存储规则。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/skill-marketplace`: 修改 Skill 包布局校验、上传请求字段和名称/描述元数据来源。

## Impact

- 后端 `SkillController`、`SkillResourceService` 和 `SkillPackageValidator` 的上传契约与 ZIP 解析流程。
- 前端 Skill 上传弹窗、上传类型、API 类型和 FormData 组装。
- Skill marketplace REST API 文档和对应的单元、契约、组件测试。
- 不新增外部依赖；继续使用 Dinghai 文件存储和现有数据库字段。
