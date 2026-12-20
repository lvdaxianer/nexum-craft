# Proposal

## Why

个人 Skill 上传已经复用了 Skill 广场的 ZIP 批量解析与原子校验，但接口层只返回批量结果中的第一个资源，导致同一个 ZIP 内的其他合法 Skill 虽然已写入个人库，却无法被调用方发现和使用。现在需要收紧个人上传契约，使其与广场的批量上传语义完全一致，同时保留免审核、立即可用的个人资源特性。

## What Changes

- 个人上传接口返回 ZIP 中全部成功创建的 Skill 资源，并保持统一的 `data.skills` 批量响应结构。
- 个人上传对批量结果中的每个资源分别记录成功审计，避免只审计首个资源。
- 个人资源继续复用广场的包结构、路径安全、大小、条目数、批量原子性和版本化规则，并在上传成功后直接可用、不进入审核队列。
- 为多 Skill 个人上传补充服务层和控制器契约测试，并同步接口文档。

## Capabilities

### New Capabilities

<!-- None. This change tightens an existing personal-library contract. -->

### Modified Capabilities

- `platform/personal-skill-library`: 明确个人批量上传必须返回并审计 ZIP 中的全部 Skill 资源。

## Impact

- 后端 `SkillResourceService` 和 `SkillController` 的个人上传返回契约。
- 个人 Skill 上传的 API 文档与后端单元/契约测试。
- 不改变广场上传、个人资源免审核状态或前端已支持的批量响应格式。
