# platform/personal-skill-library Specification

## Purpose
为用户提供与 Skill 广场共用包规则、但独立归属和免审核可用的个人 Skill 集合，并为会话同步提供可比较的稳定版本标识。

## Requirements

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
