# Spec Delta

## MODIFIED Requirements

### Requirement: Global registration uses a Runtime-readable source

Global Skill 注册 SHALL 将当前 Skill ZIP 安全物化并把直接包含 `SKILL.md` 的绝对目录传给 nexum-ai；平台对象存储 Key 和包含 Skill 顶层目录的上一级容器不得直接作为 Runtime 源路径。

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
