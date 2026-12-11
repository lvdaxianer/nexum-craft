# Proposal

## Why

Prompt 已经在数据层保存不可变版本，但管理员无法从 Prompt 广场查看历史版本，也无法在不改动当前资源状态的情况下核对某个历史正文。需要提供可追溯的版本列表和只读详情，以便确认项目使用的 Prompt 快照来源。

## What Changes

- 为 Prompt 广场增加分页的版本历史查询能力。
- 为单个 Prompt 版本增加只读详情查询，返回正文和版本审计时间。
- 在 Prompt 卡片中增加“版本记录”入口，使用组件库抽屉展示版本列表。
- 点击版本后在同一抽屉内切换到详情视图，并支持返回版本列表、关闭、加载中、空状态、失败重试和重复操作保护。
- 版本列表展示全部已生成版本，按版本号倒序，并标识当前版本；不改变现有创建/编辑生成版本的时机。
- 更新 Prompt 广场 REST API 文档和对应测试。

## Capabilities

### New Capabilities

- `platform/prompt-version-history`: 查询 Prompt 的不可变版本列表和单个版本只读详情，并保证平台隔离、逻辑删除资源不可访问和分页契约稳定。

### Modified Capabilities

- `platform/prompt-marketplace`: 增加 Prompt 版本历史的可追溯查询入口，不改变现有审核、启用、发布和项目选项门禁。

## Impact

- 后端 `prompt` 模块：版本仓储、服务、响应模型和 `PromptController` 新增 GET 路由。
- 前端 Prompt API、Pinia store、资源卡片和广场页面；复用 Element Plus `ElDrawer`、`ElButton`、`ElEmpty` 等组件。
- `apis/prompt-marketplace.md` 需补充两个版本查询接口。
- 仅读取现有 V28 `prompt_versions` 表，不新增数据库迁移，不改变 V27 → V28 迁移顺序。
