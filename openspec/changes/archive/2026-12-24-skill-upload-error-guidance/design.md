# Design

## Context

`SkillResourceService.validateDerivedMetadata` 目前只抛出没有上下文的 `INVALID_RESOURCE`，`GlobalExceptionHandler` 再映射为固定的“Skill 资源无效”。上传 ZIP 中任意一个 Skill 的描述超过数据库允许长度时，整个批次失败，但前端无法定位失败项。

## Decisions

### 1. 为领域异常增加可选的用户安全提示

`SkillDomainException` 保留原有错误分类，并增加可选 `userMessage`。只有明确构造的校验错误携带该提示；其他异常继续使用统一错误码默认文案，避免泄露内部异常信息。

### 2. 只细化元数据长度校验

名称和描述超限时返回 Skill 名称、字段和限制值。ZIP 结构、路径和存储错误仍沿用稳定的通用错误码，后续可按需继续细化。

### 3. 保持接口兼容

错误码和 HTTP 状态不变，成功响应、上传规则和公共/个人上传路径不变。前端无需新增协议分支即可展示后端 `message`。

## Recovery

ZIP 修改前创建同目录 `.bak` 备份；代码修改通过回归测试验证，失败时不写入对象存储或数据库。
