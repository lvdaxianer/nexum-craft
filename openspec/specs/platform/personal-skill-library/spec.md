# platform/personal-skill-library Specification

## Purpose
为用户提供与 Skill 广场共用包规则、但独立归属和免审核可用的个人 Skill 集合，并为会话同步提供可比较的稳定版本标识。

## Requirements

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

### Requirement: Personal Skill library is user-scoped

系统 SHALL 将个人上传资源和用户主动加入的广场资源合并为当前用户的个人 Skill 库；用户只能读取、加入或移除自己的个人库内容。

#### Scenario: User adds a public marketplace Skill
- **WHEN** 已认证用户将当前平台内可用的广场 Skill 加入个人库
- **THEN** 系统创建用户与该逻辑 Skill 的唯一绑定，并在个人库中返回当前版本

#### Scenario: User cannot read another user's personal Skill
- **WHEN** 用户请求其他用户的个人 Skill 或使用其他用户的资源标识操作个人库
- **THEN** 系统返回未找到或无权限错误，且不泄露资源包、版本或选择状态

### Requirement: Personal Skill set exposes a stable fingerprint

系统 SHALL 根据当前用户个人库中每个 Skill 的逻辑 ID、当前版本和内容摘要生成稳定指纹；个人库任一增删、选择变化或当前版本变化 SHALL 产生不同指纹。

#### Scenario: Unchanged personal Skill set keeps its fingerprint
- **WHEN** 用户个人库内容和每个 Skill 的当前版本均未变化
- **THEN** 系统返回与上次相同的个人 Skill 集合指纹

#### Scenario: Personal Skill update changes the fingerprint
- **WHEN** 用户上传新版本、移除 Skill、加入广场 Skill 或广场 Skill 切换当前版本
- **THEN** 系统返回新的个人 Skill 集合指纹

### Requirement: Personal Skill mutations are authorized and auditable

系统 SHALL 对个人上传、加入和移除执行当前用户认证、平台隔离、服务端校验和审计；审计不得包含 ZIP 内容、令牌或物理路径。

#### Scenario: Successful personal mutation is audited
- **WHEN** 用户成功上传、加入或移除个人 Skill
- **THEN** 系统记录操作者、目标 Skill、版本、动作、结果和 trace ID

#### Scenario: Unauthorized personal mutation is rejected
- **WHEN** 未认证请求或跨平台请求尝试变更个人 Skill 库
- **THEN** 系统返回稳定认证/授权错误且不改变个人库
