# Proposal

## Why

平台目前只能从项目和工作区进入会话，用户需要先理解项目结构才能快速开始一次独立对话。这使临时探索、一次性任务和需要保留上下文的短会话都被迫进入项目模式，也无法集中管理会话标签、归档和 Fork。

## What Changes

- 新增独立的会话模式入口和会话元数据资源。
- 创建会话时自动创建受控临时工作区，不创建或展示隐藏项目。
- 新增三列会话页面：标签筛选、会话列表、聊天窗口。
- 支持会话标题自动生成、手动重命名、用户标签、标签筛选、分页搜索。
- 支持会话归档、独立归档管理、恢复和归档状态下的只读边界。
- 支持 Fork，会复制完整聊天记录、标签和临时工作区内容，并生成独立会话。
- 增加会话范围的同源 Runtime 代理和幂等/补偿清理。
- 保持现有项目模式、项目列表和项目工作区生命周期语义不变。

## Capabilities

### New Capabilities

- `platform/quick-session-mode`: 独立快速会话、标签、归档、恢复和 Fork 生命周期，以及三列会话入口。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 增加独立会话的受控同源代理和归档只读校验。
- `platform/workspace-session-prompt`: 支持没有项目 Prompt 的会话临时工作区提示词。
- `workspace-resource-management`: 工作区来源增加会话临时工作区边界，项目查询排除会话来源。

## Impact

- 后端：会话、标签、临时工作区实体/仓储/服务/Controller、Flyway 迁移、Runtime Gateway 和受控代理。
- Runtime：复用现有 Session Fork 协议，不新增浏览器直连能力；补充平台桥接契约测试。
- 前端：导航、会话路由、三列页面、store、API、聊天适配器和交互测试。
- 文档：OpenSpec 能力规范、设计、任务、REST API 模块文档和实现计划。
- 数据库：新增会话、标签、关联表，并为会话来源工作区增加约束/索引。
