# Proposal

## Why

当前场景模板只有一条可变记录，发布状态与模板内容没有不可变版本边界。管理员修改模板后，无法准确说明新项目使用了哪一版，也无法在页面中查看版本历史；项目虽然已有 Prompt/Skill 快照基础，但缺少模板版本号。

## What Changes

- 为场景模板增加不可变版本历史。
- 只有管理员确认发布且草稿发生有效变化时才生成新版本。
- 增加场景模板管理页和“治理与资源 → 场景模板”入口。
- 增加版本列表和版本详情抽屉。
- 新建项目只允许选择已发布且已启用的模板版本。
- 项目创建时记录模板版本并固化 Prompt/Skill 快照。
- 保持已有项目与后续模板编辑、发布、停用、删除隔离。
- 按 V29 追加数据库迁移，不修改 V27、V28。

## Capabilities

### New Capabilities

- `platform/scenario-template-versioning`: 场景模板草稿、审核、发布、版本历史、启用停用和逻辑删除。

### Modified Capabilities

- `platform/scenario-project-creation`: 项目必须绑定已发布模板的具体版本快照；已有项目不得重新绑定。

## Impact

- 后端场景模板领域、服务、Controller、仓储、迁移和统一错误处理。
- 前端治理资源导航、场景模板管理页、版本抽屉、项目创建选择和项目详情展示。
- `apis/prompt-marketplace.md` REST 接口文档。
- OpenSpec 规格和任务资产。
