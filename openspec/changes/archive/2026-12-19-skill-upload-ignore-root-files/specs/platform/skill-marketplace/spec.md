# platform/skill-marketplace Specification

## MODIFIED Requirements

### Requirement: Skill resources are persisted with package metadata

系统 SHALL 持久化平台范围内的逻辑 Skill 与其不可变版本元数据，并将每个 Skill 包文件保存到受平台配置管理的文件存储中；上传请求只需要一个合法 ZIP 文件，系统 SHALL 从包名、包结构和 `SKILL.md` 描述生成名称与描述，并在列表响应返回稳定资源 ID、版本、标签、文件摘要、审核状态、启用状态和发布状态。一个 ZIP 可以包含多个顶层 Skill 目录，系统 SHALL 为每个合法目录创建独立 Skill 资源并以批量结果返回。多 Skill ZIP 根目录中的普通文件 SHALL 被忽略，不参与 Skill 解析、校验布局或拆出的 Skill ZIP 内容。

#### Scenario: Flat package derives name from ZIP filename

- **WHEN** 已认证且有权限的管理员上传 `code-review.zip`，且 ZIP 根目录直接包含 `SKILL.md`
- **THEN** 系统以 `code-review` 作为逻辑 Skill 名称，提取 `SKILL.md` 的 `description`，创建一个版本并以 `PENDING`、停用、下架状态返回

#### Scenario: Upload creates a pending resource

- **WHEN** 已认证且有权限的管理员上传合法 Skill ZIP
- **THEN** 系统创建一个待审核、停用、下架的逻辑 Skill 资源，并保存其当前版本

#### Scenario: Single-directory package derives name from the directory

- **WHEN** 管理员上传 `code-review.zip`，且 ZIP 中所有内容位于唯一顶层目录 `code-review/` 下并包含 `code-review/SKILL.md`
- **THEN** 系统以顶层目录名 `code-review` 作为逻辑 Skill 名称，提取 `SKILL.md` 的 `description`，创建一个待审核版本

#### Scenario: Multi-directory package creates independent Skills

- **WHEN** 管理员上传 `zz.zip`，且 ZIP 包含 `A/SKILL.md`、`B/SKILL.md` 和 `C/SKILL.md` 及各自目录内容
- **THEN** 系统创建名称分别为 `A`、`B`、`C` 的三个独立逻辑 Skill，每个 Skill 保存自己的独立 ZIP 内容、描述、摘要和待审核版本

#### Scenario: Multi-directory upload returns a batch result

- **WHEN** 合法 ZIP 包含一个或多个 Skill 目录
- **THEN** `POST /api/v1/skills` 成功响应的 `data.skills` 是创建资源列表，单目录上传也使用该列表结构

#### Scenario: Missing description does not block a valid package

- **WHEN** 合法 Skill 包的 `SKILL.md` 没有可解析的 `description` 字段
- **THEN** 系统将对应版本描述保存为空，仍按待审核、停用、下架状态创建版本，且新上传标签为空数组

#### Scenario: Invalid package layout is rejected without a resource

- **WHEN** ZIP 缺少合法的 `SKILL.md`，或包结构不满足扁平包/唯一顶层目录规则
- **THEN** 系统返回稳定校验错误且不创建逻辑 Skill 或版本

#### Scenario: Invalid package is rejected without a resource

- **WHEN** 上传内容不是合法 ZIP 或无法读取
- **THEN** 系统返回稳定校验错误且不创建逻辑 Skill、版本、文件对象或成功审计记录

#### Scenario: Root files are ignored for directory packages

- **WHEN** 多 Skill ZIP 包含 `A/SKILL.md`、`B/SKILL.md` 以及根目录的 `MANIFEST.md`、`README.md` 等普通文件
- **THEN** 系统忽略根目录普通文件，只按顶层 Skill 目录创建 `A`、`B`，且这些文件不会进入任一 Skill 的 ZIP 内容

#### Scenario: Invalid package layout is rejected without a resource

- **WHEN** ZIP 缺少合法的 `SKILL.md`，某个顶层 Skill 目录缺少直接的 `SKILL.md`，或存在无法归属到唯一顶层 Skill 目录的目录条目
- **THEN** 系统返回稳定校验错误且不留下可见逻辑 Skill、版本或半成品元数据

#### Scenario: One invalid Skill rejects the whole batch

- **WHEN** 多 Skill ZIP 中任一目录缺少 `SKILL.md`、名称不合法、同批次名称重复或违反包限制
- **THEN** 整个上传批次失败，不创建或暴露其中任何 Skill、版本、文件对象或成功审计记录

#### Scenario: Package limits and path safety remain enforced

- **WHEN** 上传文件超过大小、解压大小或条目数限制，或包含绝对路径、反斜杠路径、`.`、`..`、重复条目或非 ZIP 内容
- **THEN** 系统返回稳定校验错误且不写入可见逻辑 Skill、版本或文件对象
