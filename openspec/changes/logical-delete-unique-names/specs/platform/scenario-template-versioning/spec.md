# Spec Delta

## ADDED Requirements

### Requirement: Deleted template names can be reused

系统 SHALL 只在 `deleted=false` 范围内校验同平台场景模板规范化名称唯一性；逻辑删除的模板必须保留版本和项目快照引用，但不得继续占用名称。

#### Scenario: Recreate a deleted template with the same name

- **WHEN** 管理员逻辑删除场景模板后创建同平台同名场景模板
- **THEN** 新模板创建成功且拥有不同 ID，已删除模板的版本和项目快照仍被保留

#### Scenario: Active template names remain unique

- **WHEN** 管理员创建与同平台未逻辑删除模板规范化名称相同的模板
- **THEN** 系统返回稳定的 `409 CONFLICT`，且不创建重复活动模板
