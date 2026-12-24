# Spec Delta

## MODIFIED Requirements

### Requirement: Personal Skill uploads reuse package safety rules and bypass review

系统 SHALL 使用与 Skill 广场相同的 ZIP 结构、路径安全、大小、条目数量、批量原子性和版本化规则处理个人上传；个人上传成功后 SHALL 为 ZIP 中每个不与现有公共 Skill 同名的合法 Skill 创建个人资源，全部直接处于当前用户可用状态，不要求人工审核，并在 `data.skills` 中返回全部实际创建或更新的资源。与公共 Skill 同名的个人上传项 SHALL 被忽略，不得覆盖公共资源，也不得导致整个批次失败。

#### Scenario: User uploads a valid personal Skill package
- **WHEN** 已认证用户上传一个包含一个或多个合法 Skill 的 ZIP，且其中部分 Skill 不与公共资源同名
- **THEN** 系统跳过公共同名项，保存每个不冲突 Skill 的个人归属和不可变版本，全部直接标记为可用，并在个人库响应中返回实际创建或更新的资源

#### Scenario: Personal batch response preserves every resource
- **WHEN** 合法 ZIP 解析出多个独立 Skill，且其中存在公共同名项
- **THEN** `POST /api/v1/skills/mine` 成功响应的 `data.skills` 包含每个实际创建或更新的资源，不包含被跳过的公共同名项，且每个返回资源对应一条成功个人上传审计记录

#### Scenario: All public duplicates are ignored
- **WHEN** 合法 ZIP 中的每个 Skill 名称都已被同平台公共 Skill 占用
- **THEN** 系统成功返回空的 `data.skills` 列表，不创建个人资源、版本或对象存储，也不改变公共 Skill 状态

#### Scenario: Existing personal Skill keeps versioned update behavior
- **WHEN** ZIP 中的 Skill 名称已属于当前用户的个人资源
- **THEN** 系统按现有版本化规则创建新个人版本，不将其作为公共同名项跳过

#### Scenario: Invalid personal package is rejected
- **WHEN** 个人上传的 ZIP 不合法、包含路径穿越或批量中存在任一无效 Skill
- **THEN** 系统返回稳定校验错误，不创建个人资源、版本或对象存储残留，也不记录成功上传审计
