# Spec Delta

## ADDED Requirements

### Requirement: Deleted prompt names can be reused

系统 SHALL 只在 `deleted=false` 范围内校验同平台 Prompt 规范化名称唯一性；逻辑删除的 Prompt 必须保留历史版本和审计数据，但不得继续占用名称。

#### Scenario: Recreate a deleted prompt with the same name

- **WHEN** 用户逻辑删除 Prompt 后创建同平台同名 Prompt
- **THEN** 新 Prompt 创建成功且拥有不同 ID，已删除 Prompt 的历史版本仍被保留

#### Scenario: Active prompt names remain unique

- **WHEN** 用户创建与同平台未逻辑删除 Prompt 规范化名称相同的 Prompt
- **THEN** 系统返回稳定的 `409 CONFLICT`，且不创建重复活动 Prompt
