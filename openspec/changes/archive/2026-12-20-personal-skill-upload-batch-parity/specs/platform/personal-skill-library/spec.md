# Spec Delta

## MODIFIED Requirements

### Requirement: Personal Skill uploads reuse package safety rules and bypass review

系统 SHALL 使用与 Skill 广场相同的 ZIP 结构、路径安全、大小、条目数量、批量原子性和版本化规则处理个人上传；个人上传成功后 SHALL 为 ZIP 中的每个合法 Skill 创建个人资源，全部直接处于当前用户可用状态，不要求人工审核，并在 `data.skills` 中返回全部创建资源。

#### Scenario: User uploads a valid personal Skill package
- **WHEN** 已认证用户上传一个包含一个或多个合法 Skill 的 ZIP
- **THEN** 系统保存每个 Skill 的个人归属和不可变版本，全部直接标记为可用，并在个人库响应中返回全部资源

#### Scenario: Personal batch response preserves every resource
- **WHEN** 合法 ZIP 解析出多个独立 Skill
- **THEN** `POST /api/v1/skills/mine` 成功响应的 `data.skills` 包含每个创建资源，且每个资源对应一条成功个人上传审计记录

#### Scenario: Invalid personal package is rejected
- **WHEN** 个人上传的 ZIP 不合法、包含路径穿越或批量中存在任一无效 Skill
- **THEN** 系统返回稳定校验错误，不创建个人资源、版本或对象存储残留，也不记录成功上传审计
