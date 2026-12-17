# Spec Delta

## Purpose

为工作区和快速会话提供可恢复、可诊断的复杂需求预分析能力，让主 Coding
Loop 在不改变平台会话历史的前提下获得结构化的任务、依赖和执行上下文。

## ADDED Requirements

### Requirement: Complex prompts receive automatic requirement analysis

Runtime SHALL 对每个新用户 Prompt 在主 Coding Loop 前执行一次需求编排分析，并将结构化结果转换为当前 Run 的临时系统上下文。

#### Scenario: Complex prompt is decomposed

- **WHEN** 用户提交包含多个模块、交付物或依赖关系的复杂需求
- **THEN** Runtime 自动执行需求编排，校验分析结果，并将任务、依赖、风险和执行建议提供给主 Coding Loop

#### Scenario: Simple prompt remains direct

- **WHEN** 用户提交不需要拆解的简单需求
- **THEN** 编排结果不注入额外任务上下文，主 Coding Loop 仍直接处理原始 Prompt

### Requirement: Requirement analysis is isolated to the current run

需求编排生成的临时上下文 SHALL 只属于当前 Session 的当前 Run，不得写入 canonical message history 或污染后续 Run。

#### Scenario: Run completes after analysis

- **WHEN** 当前 Run 完成、失败或取消
- **THEN** 编排上下文随当前 Run 结束，历史消息仍只包含平台原有的 canonical 消息

#### Scenario: Same session receives a new prompt

- **WHEN** 同一 Session 后续再次收到用户 Prompt
- **THEN** Runtime 为新 Run 重新分析当前 Prompt，不复用上一 Run 的编排上下文

### Requirement: Requirement analysis degrades safely

需求编排模型调用、结构化解析或依赖校验失败时 SHALL 记录可诊断的 Plugin Runtime 结果，并继续使用原始 Prompt 执行主 Coding Loop。

#### Scenario: Orchestration model fails

- **WHEN** 编排模型超时、不可用或返回无效结构
- **THEN** 主 Coding Loop 继续执行原始 Prompt，且不会创建半初始化的任务记录或阻塞会话

#### Scenario: Invalid dependency graph is returned

- **WHEN** 编排结果包含重复任务、未知依赖或循环依赖
- **THEN** Runtime 丢弃该编排结果、保留诊断信息，并继续执行原始 Prompt

### Requirement: Plugin reasoning remains observable through the Chat Protocol

需求编排 Plugin 的模型推理和诊断事件 SHALL 通过现有 Nexum Session 事件流提供给已授权的 ChatSurface，且不得绕过平台 Bridge 直接暴露 Runtime 管理端口。

#### Scenario: Authorized client observes plugin events

- **WHEN** 已授权客户端订阅当前 Session 的事件流并提交需求
- **THEN** 客户端可按事件序列观察 Plugin 的分析状态或结果，并继续接收主 Coding Loop 事件

#### Scenario: Unauthorized client requests plugin events

- **WHEN** 未通过平台 Session/Delivery Bridge 的客户端请求 Runtime 事件
- **THEN** 平台按现有认证和会话归属规则拒绝请求，不泄露 Plugin 内容
