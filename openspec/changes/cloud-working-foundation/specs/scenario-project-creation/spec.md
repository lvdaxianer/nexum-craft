# Spec Delta

## Purpose

让项目创建以场景模板为入口，把 AI 问答和代码交付的资源、阶段和会话规则表达为统一向导，避免用户先创建空项目再自行拼装工作区。

## ADDED Requirements

### Requirement: Project creation starts with a scenario

系统 SHALL 在新建项目向导中先要求用户选择已启用的场景模板；场景模板决定资源配置、阶段条和会话策略。

#### Scenario: Choose the QA scenario

- **WHEN** 用户选择 AI 问答场景
- **THEN** 向导只要求参考资料、项目资料和双模型，不要求代码来源，并说明项目将使用长期主会话

#### Scenario: Choose the delivery scenario

- **WHEN** 用户选择代码交付场景
- **THEN** 向导要求用户选择 Git 仓库、普通文件夹或空白探索作为代码来源，并展示需求分析、PRD、OpenSpec、开发、测试、部署验收阶段

#### Scenario: Hide unavailable scenarios

- **WHEN** 场景模板未启用或不在当前平台可用范围内
- **THEN** 向导展示为不可选状态，不允许通过请求参数绕过前端限制创建

### Requirement: Creation requires both model types

系统 SHALL 在所有支持 AI 的场景中要求一个文本生成模型和一个多模态模型，且创建按钮只有在两者均有效时可用。

#### Scenario: Missing multimodal model blocks creation

- **WHEN** 用户只选择文本生成模型
- **THEN** 页面明确提示多模态模型必选，创建请求不会提交

#### Scenario: Server rejects an incomplete model selection

- **WHEN** 客户端绕过页面提交缺少任一模型的请求
- **THEN** 服务端返回字段级校验错误，不创建项目

### Requirement: Creation completes by entering a session

系统 SHALL 将主提交动作命名为“创建项目并进入会话”，初始化成功后直接打开首个会话，不经过没有上下文的空白项目详情页。

#### Scenario: Successful creation redirects to the session

- **WHEN** 初始化 Saga 返回 `READY`
- **THEN** 页面使用响应中的项目、工作区和会话标识进入统一会话工作台

#### Scenario: Creation failure remains recoverable

- **WHEN** 初始化 Saga 返回 `FAILED` 或暂时不可用
- **THEN** 页面展示失败检查点、错误码和“重试初始化”动作，保留用户已填写内容
