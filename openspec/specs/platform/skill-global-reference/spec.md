# platform/skill-global-reference Specification

## Purpose

为平台管理员提供可审计、可恢复的 Runtime Global Skill 引用能力，并保证平台 Skill 状态与 nexum-ai 全局 Registry 不会因审核、启停或版本变化而失配。

## Requirements

### Requirement: Global reference requires an eligible current Skill

系统 SHALL 只允许当前版本审核通过且已启用的逻辑 Skill 被引用到 Runtime Global Registry；发布状态不作为引用全局的前置条件。

#### Scenario: Eligible Skill can be referenced globally

- **WHEN** 管理员引用一个当前版本已审核通过且已启用的 Skill
- **THEN** 系统注册该 Skill 到 Runtime Global Registry，并将引用状态返回为已引用

#### Scenario: Ineligible Skill is rejected

- **WHEN** 管理员引用待审核、已驳回、已停用或非当前版本的 Skill
- **THEN** 系统返回稳定业务错误，Runtime 和平台 Skill 状态均不改变

### Requirement: Global reference operations are authorized and version guarded

系统 SHALL 提供引用全局和取消全局的独立写操作；操作必须校验平台范围、Skill 管理权限和逻辑资源并发版本。

#### Scenario: Reference and cancel use the Skill resource version

- **WHEN** 管理员使用当前 `resourceLockVersion` 引用或取消全局
- **THEN** 系统执行对应操作并返回最新 Skill 摘要

#### Scenario: Stale global operation is rejected

- **WHEN** 请求携带的 `resourceLockVersion` 已过期
- **THEN** 系统返回 `SKILL_VERSION_CONFLICT`，不调用 Runtime 且不改变引用状态

### Requirement: Global registration uses a Runtime-readable source

系统 SHALL 将当前 Skill ZIP 安全物化为 Runtime 可访问的绝对目录，并把直接包含 `SKILL.md` 的绝对目录传给 nexum-ai 注册 Global Skill；平台对象存储 Key 和包含 Skill 顶层目录的上一级容器不得直接作为 Runtime 路径。

#### Scenario: Wrapped Skill package registers its package directory

- **WHEN** 当前 Skill ZIP 使用合法的单顶层目录结构，例如 `commit/SKILL.md`
- **THEN** 平台保留 `commit/SKILL.md` 的物化结构，并向 Runtime 传入 `.../commit` 目录，而不是传入不直接包含 `SKILL.md` 的上级目录

#### Scenario: Flat Skill package registers the materialized root

- **WHEN** 当前 Skill ZIP 直接包含 `SKILL.md`
- **THEN** 平台向 Runtime 传入物化根目录，该目录直接包含 `SKILL.md`

#### Scenario: Successful registration materializes the current package

- **WHEN** Skill 包存在且 Runtime Global 注册成功
- **THEN** 平台保存全局引用状态，Runtime 能够按 Skill 名称读取该物化目录

#### Scenario: Unsafe or unavailable source is rejected

- **WHEN** Skill ZIP 无法读取、解压越过目标目录或共享目录不可用
- **THEN** 系统返回稳定的 Skill/Runtime 错误，不保存已引用状态

### Requirement: Global reference is automatically invalidated by Skill mutations

系统 SHALL 在停用、驳回、编辑或上传新版本、切换当前版本和删除 Skill 前取消 Runtime Global 引用；取消失败时不得继续执行会改变 Skill 可用内容或状态的操作。

#### Scenario: Disabling a globally referenced Skill

- **WHEN** 管理员停用已引用全局的 Skill
- **THEN** 系统先取消 Runtime 引用，取消成功后再停用并清除平台全局引用状态

#### Scenario: Version mutation clears global reference

- **WHEN** 管理员上传编辑版本或切换当前版本
- **THEN** 系统取消旧版本的 Runtime 引用，变更完成后 Skill 处于未引用状态，且不会自动引用新版本

#### Scenario: Runtime cancellation failure preserves the active state

- **WHEN** Runtime 注销失败
- **THEN** 系统拒绝目标 Skill 变更，保留原平台状态和全局引用状态，并返回可重试错误

### Requirement: Global operations are idempotent and auditable

系统 SHALL 让重复引用、重复取消和重试请求达到同一最终状态，并记录成功或业务拒绝的操作者、Skill、版本、动作和 trace ID；日志不得包含 ZIP 内容、令牌或内部文件内容。

#### Scenario: Repeating a global reference

- **WHEN** 已引用同一当前版本的 Skill 再次执行引用全局
- **THEN** 系统不创建重复注册，返回已引用状态

#### Scenario: Repeating cancellation

- **WHEN** 未引用全局的 Skill 再次执行取消全局
- **THEN** 系统返回未引用状态，不产生额外 Runtime 副作用
