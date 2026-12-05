# Proposal

## Why

Skill 广场当前按版本记录返回列表，同一逻辑 Skill 的多个版本会被渲染成多张相同卡片，导致审核数量、分页数量和用户对资源数量的理解都不准确。版本历史已经提供了版本查看入口，因此广场主列表应回到“一个逻辑 Skill 一张卡片”的展示模型。

## What Changes

- 已审核 Tab 按逻辑 Skill 去重，优先展示当前版本；没有当前版本时展示该逻辑 Skill 的最新已审核版本。
- 待审核 Tab 按逻辑 Skill 去重，每个逻辑 Skill 只展示最新待审核版本；更早版本仍可在版本历史中查看。
- 后端列表查询按逻辑 Skill 维度分页，返回的 `total` 与卡片数量一致。
- 前端 Store 增加按逻辑 Skill ID 的兜底去重，兼容历史接口数据或异常重复数据。
- 版本历史、版本审核、精确下载、当前版本切换和物理文件保留规则不变。

## Capabilities

### New Capabilities

- 无。

### Modified Capabilities

- `platform/skill-marketplace`: 修改审核 Tab 列表的展示粒度，从版本记录调整为逻辑 Skill，并明确各 Tab 的代表版本选择规则。

## Impact

- 后端 `SkillResourceVersionRepository` 与 `SkillResourceService.list` 的查询和分页逻辑。
- 前端 Skill 类型、Pinia Store、Skill 广场列表和现有列表测试。
- Skill REST API 文档与 OpenSpec 列表契约。
- 不新增数据库表、不改变对象存储、不影响版本历史和独立会话快照。
