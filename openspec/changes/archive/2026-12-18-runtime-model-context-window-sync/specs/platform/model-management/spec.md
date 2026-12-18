# Spec Delta

## MODIFIED Requirements

### Requirement: Model form supports create and edit

系统 SHALL 通过右侧抽屉中的表单完成模型新增和编辑，表单必须校验名称、模型标识、类型、上下文长度和最大输出 token 数等必填信息；最大输出 token 数 SHALL 为正整数且不得超过上下文长度。

#### Scenario: Create a valid model

- **WHEN** 管理员填写包含上下文长度和最大输出 token 数的合法模型信息并提交新增表单
- **THEN** 系统保存两个容量字段，在列表中展示模型及其类型和启用状态，并在后续 Runtime 同步时使用已保存值

#### Scenario: Reject invalid model capacity

- **WHEN** 管理员未填写最大输出 token 数，或填写的值大于上下文长度
- **THEN** 系统保留抽屉和用户输入，标注容量字段错误且不创建或修改模型

#### Scenario: Reject invalid model form

- **WHEN** 管理员提交缺少名称、模型标识、类型或其他必填项的表单
- **THEN** 系统保留抽屉和用户输入，标注字段错误且不创建或修改模型

#### Scenario: Edit an existing model

- **WHEN** 管理员打开某个模型的编辑操作
- **THEN** 右侧抽屉以该模型当前上下文长度和最大输出 token 数填充表单，提交后只更新对应模型
