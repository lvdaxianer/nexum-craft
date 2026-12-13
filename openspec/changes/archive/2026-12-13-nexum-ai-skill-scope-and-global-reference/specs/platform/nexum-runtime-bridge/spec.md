# Spec Delta

## MODIFIED Requirements

### Requirement: Template skills are registered and enabled for the session

系统 SHALL 在会话可用前，将已安全解压的模板 Skill 目录作为 Session 私有 Skill 添加到目标 Session；模板 Skill 不得因为项目初始化而注册为 Runtime Global Skill。重复执行 SHALL 按 Skill 目录和 Session 幂等处理。

#### Scenario: Register and enable a template skill

- **WHEN** 项目快照包含一个有效 Skill 包且目标 Session 创建成功
- **THEN** 平台使用 Session Skill API 将该 Skill 的私有目录添加到目标 Session，Runtime 目标 Session 的 Skill 列表包含该 Skill 且状态为启用，Global Registry 不新增该模板 Skill

#### Scenario: Runtime registration fails

- **WHEN** Skill 目录无效、Session Skill 添加接口失败或会话初始化失败
- **THEN** 平台不将项目标记为成功初始化，返回稳定的 Runtime/Skill 失败结果，并允许后续重试补齐缺失步骤

#### Scenario: Reconcile an already registered skill

- **WHEN** 同一项目的重试请求再次处理已有会话绑定的模板 Skill
- **THEN** 系统复用现有 Session 绑定，不产生 Global 注册或重复私有副本，并最终确保 Skill 对当前 Session 处于启用状态

## ADDED Requirements

### Requirement: Runtime Skill requests use the current nexum-ai scope contract

系统 SHALL 使用 nexum-ai 当前的 Skill API 语义：Global 注册携带 `name` 与 Runtime 可读的 `path`，Global 注销按 Skill 名称执行，Session 私有 Skill 使用 Session Skill POST 接口添加。

#### Scenario: Register a global skill with name and path

- **WHEN** 平台执行 Skill 广场的全局引用
- **THEN** Runtime 收到包含 `name` 和绝对 `path` 的 Global 注册请求，不收到旧的 `address` 字段

#### Scenario: Add multiple session skills in one request

- **WHEN** 项目模板包含多个 Skill
- **THEN** 平台通过 Runtime 支持的批量 Session Skill 请求一次添加这些 Skill，且每个 Skill 都带有名称和私有目录路径

#### Scenario: Unregister a global skill by name

- **WHEN** 平台取消 Skill 广场的全局引用
- **THEN** Runtime 按 Skill 名称注销 Global Registry 中的对应 Skill，不删除平台对象存储中的 Skill 包

