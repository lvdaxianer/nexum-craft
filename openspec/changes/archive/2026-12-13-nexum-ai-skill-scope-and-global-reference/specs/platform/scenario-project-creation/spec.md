# Spec Delta

## MODIFIED Requirements

### Requirement: Session prompt and skill provisioning are bounded

系统 SHALL 按内置目录规则、项目 Prompt 快照、用户补充的顺序拼装提示词，并把快照 Skill 安全解压到工作区 `.nexum/skills/` 内；创建或恢复会话时 SHALL 将项目 Prompt 作为 Session Prompt 注入，并将每个快照 Skill 作为私有 Skill 添加并启用到该会话，不得注册为 Runtime Global Skill。

#### Scenario: Create a template-backed session

- **WHEN** 使用包含 Prompt 和一个或多个 Skill 的已发布场景模板创建项目
- **THEN** 系统使用项目快照创建会话，Runtime 收到组合后的 Session Prompt，工作区包含安全解压的 Skill，且每个 Skill 只绑定并启用在当前 Session 中，不新增 Global Registry 注册

#### Scenario: Restore a template-backed session

- **WHEN** 用户首次进入或重试创建一个已有项目工作区但尚未完成会话绑定的项目
- **THEN** 系统只读取项目创建时的 Prompt/Skill 快照，补齐文件和当前 Session 私有 Skill 绑定，不重新读取源模板当前内容

#### Scenario: Provisioning is idempotent across retries

- **WHEN** 同一项目会话初始化请求因 Runtime 或网络失败后重复执行
- **THEN** 系统不得创建重复的 Global Skill 注册或 Session 私有绑定，成功重试后项目进入可用状态，失败时保留可诊断且可重试的状态

#### Scenario: Template has no skills

- **WHEN** 场景模板只包含 Prompt 而不包含 Skill
- **THEN** 系统仍注入 Session Prompt 并创建会话，不调用任何 Skill 注册或绑定接口

#### Scenario: Reject skill archive path traversal

- **WHEN** 快照 Skill 包含越过目标目录的 ZIP 条目
- **THEN** 系统返回 `SKILL_PROVISION_FAILED` 且不写出工作区边界

