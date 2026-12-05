# Spec Delta

## MODIFIED Requirements

### Requirement: Skill resources are persisted with package metadata

系统 SHALL 持久化平台范围内的 Skill 元数据，并将 Skill 包文件保存到受平台配置管理的文件存储中；上传请求只需要一个合法 ZIP 文件，系统 SHALL 从包名、包结构和 `SKILL.md` 描述生成名称与描述，并在列表响应返回稳定资源 ID、版本、标签、文件摘要、审核状态、启用状态和发布状态。

#### Scenario: Flat package derives name from ZIP filename

- **WHEN** 已认证且有权限的管理员上传 `code-review.zip`，且 ZIP 根目录直接包含 `SKILL.md`
- **THEN** 系统以 `code-review` 作为 Skill 名称，提取 `SKILL.md` 的 `description`，保存资源并以 `PENDING`、停用、下架状态返回

#### Scenario: Upload creates a pending resource

- **WHEN** 已认证且有权限的管理员上传一个合法 Skill ZIP 文件
- **THEN** 系统保存 Skill 资源与文件元数据，并以 `PENDING`、停用、下架状态返回资源

#### Scenario: Single-directory package derives name from the directory

- **WHEN** 管理员上传 `code-review.zip`，且 ZIP 中所有内容位于唯一顶层目录 `code-review/` 下并包含 `code-review/SKILL.md`
- **THEN** 系统以顶层目录名 `code-review` 作为 Skill 名称，提取 `SKILL.md` 的 `description`，保存资源并以 `PENDING`、停用、下架状态返回

#### Scenario: Missing description does not block a valid package

- **WHEN** 合法 Skill 包的 `SKILL.md` 没有可解析的 `description` 字段
- **THEN** 系统将描述保存为空，仍按待审核、停用、下架状态创建资源，且新上传标签为空数组

#### Scenario: Invalid package layout is rejected without a resource

- **WHEN** ZIP 缺少根目录 `SKILL.md` 和唯一顶层目录 `SKILL.md`，包含多个顶层目录，或在单目录布局外混入顶层文件
- **THEN** 系统返回稳定校验错误且不留下可见 Skill 资源或半成品元数据

#### Scenario: Invalid package is rejected without a resource

- **WHEN** 上传文件超过限制、类型不允许、包含不安全路径、缺少合法布局中的 `SKILL.md` 或无法解析为 ZIP
- **THEN** 系统返回稳定校验错误且不留下可见 Skill 资源或半成品元数据

#### Scenario: Package limits and path safety remain enforced

- **WHEN** 上传文件超过大小、解压大小或条目数限制，或包含不安全路径、重复条目或非 ZIP 内容
- **THEN** 系统返回稳定校验错误且不写入可见资源
