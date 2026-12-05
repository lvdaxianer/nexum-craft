# platform/delivery-workflow Specification

## Purpose
为工作区提供从原始需求文档到测试环境部署验收的可追溯交付闭环，使每一轮交付的阶段、产物、审核决定和执行证据在刷新、恢复和后续复盘时保持一致。

## Requirements

### Requirement: Workspace has one immutable source material

系统 SHALL 允许工作区创建一份原始需求材料，并返回可用于后续交付轮次引用的材料标识；材料创建后不得被第二份初始材料覆盖。

#### Scenario: Upload initial requirement material
- **WHEN** 已认证用户向有权访问的工作区提交合法的需求材料
- **THEN** 系统保存材料元数据和内容摘要，返回材料标识，并允许创建交付轮次

#### Scenario: Duplicate initial material is rejected
- **WHEN** 同一工作区已经存在初始需求材料时再次提交初始材料
- **THEN** 系统返回稳定冲突错误且不改变原材料

### Requirement: Delivery round owns an ordered six-stage pipeline

系统 SHALL 为工作区创建交付轮次，并按需求分析、PRD、OpenSpec、研发、测试、部署与验收的固定顺序维护当前阶段和轮次状态。

#### Scenario: Create delivery round
- **WHEN** 用户基于工作区初始材料创建交付轮次
- **THEN** 系统返回轮次、当前阶段、阶段列表和可恢复的轮次标识

#### Scenario: Refresh round state
- **WHEN** 用户重新加载同一轮次
- **THEN** 系统返回与此前一致的当前阶段、轮次状态和已生成产物索引

### Requirement: Stage artifacts are versioned and traceable

系统 SHALL 为每个阶段保存不可变的产物版本，并记录产物来源、生成轮次、前一版本关联和执行摘要；新版本不得覆盖已保存版本。

#### Scenario: Generate a stage artifact
- **WHEN** 当前阶段的生成请求被接受并完成
- **THEN** 系统保存递增版本的产物内容和摘要，并将其置为待人工审核

#### Scenario: Compare artifact versions
- **WHEN** 用户请求同一阶段的相邻产物版本对比
- **THEN** 系统返回两个版本的内容关系和可展示的变更摘要

### Requirement: Human review gates stage advancement

系统 SHALL 只允许待审核产物被审核，并且只有审核通过才能推进轮次到下一阶段；驳回必须保留旧版本并允许生成新版本。

#### Scenario: Approve current artifact
- **WHEN** 当前阶段存在待审核产物且有权限的用户提交审核通过
- **THEN** 系统记录审核人和时间，将产物标记为已审核，并推进到下一阶段；部署验收阶段通过后轮次完成

#### Scenario: Reject current artifact
- **WHEN** 有权限的用户驳回待审核产物并提交修改意见
- **THEN** 系统保留被驳回版本和意见，当前阶段回到可重新生成状态，不推进到下一阶段

#### Scenario: Invalid stage transition is rejected
- **WHEN** 用户尝试审核未生成、生成中或已审核产物，或直接跳过当前阶段
- **THEN** 系统返回稳定冲突错误且不改变轮次状态

### Requirement: Test and deployment stages produce acceptance evidence

系统 SHALL 在测试和部署阶段保存执行状态、结果摘要、时间和可关联的输出证据；部署验收只有在部署和健康检查均成功后才能通过。

#### Scenario: Test execution completes
- **WHEN** 固定测试工作区中的受控测试命令执行完成
- **THEN** 系统保存测试结果和报告引用，并生成待审核的测试产物

#### Scenario: Deployment health check succeeds
- **WHEN** 受控部署执行成功且部署目标健康检查通过
- **THEN** 系统保存部署记录和验收报告，并允许用户审核完成本轮交付

#### Scenario: Deployment or health check fails
- **WHEN** 部署执行失败或健康检查未通过
- **THEN** 系统保存失败原因和执行证据，轮次不得标记为已完成，并返回可恢复的失败状态

### Requirement: Delivery data is scoped and write operations are repeat-safe

系统 SHALL 对材料、轮次、产物、审核和部署操作执行当前平台及工作区权限校验，并使可重试的写请求不会重复创建核心业务记录或重复推进阶段。

#### Scenario: Cross-platform access is denied
- **WHEN** 用户使用不属于当前平台或无权访问的工作区、轮次或产物标识请求数据
- **THEN** 系统返回未授权或资源不可见错误且不泄露目标资源详情

#### Scenario: Repeated approval is idempotent
- **WHEN** 同一审核请求因网络重试被重复提交
- **THEN** 系统返回同一审核结果且只推进一次阶段、不重复生成审核记录
