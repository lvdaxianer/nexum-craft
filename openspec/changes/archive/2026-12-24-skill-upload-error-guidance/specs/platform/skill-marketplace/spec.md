# Spec Delta

## ADDED Requirements

### Requirement: Skill upload validation errors are actionable

系统 SHALL 保持 `SKILL_INVALID_RESOURCE` 的稳定错误码和 HTTP 状态；当 Skill 名称或 `SKILL.md` 描述违反服务端长度约束时，错误响应的 `message` SHALL 明确指出 Skill 名称、字段和允许长度，帮助用户修复 ZIP 后重试。

#### Scenario: Description exceeds the limit
- **WHEN** ZIP 中某个 Skill 的 `SKILL.md` description 超过 500 字符
- **THEN** 上传返回 `SKILL_INVALID_RESOURCE`，并在 message 中指出该 Skill、`description` 字段和 500 字符限制

#### Scenario: Existing valid upload contract remains stable
- **WHEN** ZIP 中所有 Skill 的结构和元数据均合法
- **THEN** 上传成功响应结构与现有公共/个人 Skill 上传接口保持不变
