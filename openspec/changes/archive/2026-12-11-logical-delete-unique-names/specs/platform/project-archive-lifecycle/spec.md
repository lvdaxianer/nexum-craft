# Spec Delta

## ADDED Requirements

### Requirement: Deleted project names can be reused without active duplicates

系统 SHALL 只在 `deleted=false` 范围内校验同平台项目名称唯一性，且名称比较必须大小写不敏感；逻辑删除的项目及其关联历史数据必须保留。

#### Scenario: Recreate a deleted project with the same name

- **WHEN** 用户逻辑删除项目后创建同平台同名项目
- **THEN** 新项目创建成功且拥有不同 ID，已删除项目的历史记录仍被保留

#### Scenario: Active project names remain case-insensitively unique

- **WHEN** 用户创建与同平台未逻辑删除项目仅大小写不同的项目
- **THEN** 系统返回稳定的 `409 CONFLICT`，且不创建重复活动项目
