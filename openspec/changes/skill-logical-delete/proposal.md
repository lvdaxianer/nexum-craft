# Proposal

## Why

已停用、已下架的 Skill 被场景模板引用时，当前删除接口仍尝试物理删除资源和版本文件，因外键约束返回 409。删除 Skill 不应破坏已经发布的场景模板或历史版本快照，因此需要改为可追踪的逻辑删除。

## What Changes

- 将满足删除条件的 Skill 标记为已删除，并从后续资源列表与可选项中排除。
- 保留 Skill 版本记录、ZIP 文件和场景模板关联，保证历史快照与已发布模板继续可用。
- 保留已启用或已发布 Skill 的删除保护和并发版本校验。
- 更新管理端删除确认文案，明确说明场景模板引用不受影响。
- 增加领域、服务和界面回归测试，覆盖逻辑删除及不再物理删除文件/版本的行为。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/skill-marketplace`: 将 Skill 删除从物理清理调整为可保留引用的逻辑删除。

## Impact

- 后端 Skill 领域模型与 `SkillResourceService.delete` 删除流程。
- Skill 删除服务测试与领域测试。
- 前端 Skill 广场删除确认文案。
- 不新增数据库迁移；复用现有 `skill_resources.deleted` 字段以及现有查询过滤。
