# Proposal

## Why

个人 Skill ZIP 可以包含与 Skill 广场相同的通用 Skill 包。当前上传流程把公共同名资源当作个人资源归属冲突，直接返回 `SKILL_INVALID_STATE`，导致整个 ZIP 无法上传。个人上传应忽略已经存在的公共同名项，让其他不冲突的 Skill 正常进入个人库。

## What Changes

- 个人 Skill 批量上传遇到平台内已有公共同名 Skill 时跳过该项，不再让整个批次失败。
- ZIP 中其他合法且不冲突的 Skill 继续按现有规则保存、审核豁免并直接可用。
- 如果 ZIP 中全部 Skill 都与公共资源同名，接口返回成功的空 `data.skills` 列表，不创建新资源或对象。
- 个人用户自己已有的同名 Skill 仍按现有版本化规则更新。

## Capabilities

### New Capabilities

<!-- None: this change modifies the existing personal Skill library behavior. -->

### Modified Capabilities

- `platform/personal-skill-library`: 个人上传批次忽略公共同名 Skill，保留其余资源的成功上传语义。

## Impact

- Backend: `SkillResourceService` 的个人批量上传规划逻辑及测试。
- API: `POST /api/v1/skills/mine` 的成功响应结构不变；同名公共 Skill 从失败项变为跳过项。
- Database and storage: 不新增迁移；被跳过的包不会写入对象存储或数据库。
