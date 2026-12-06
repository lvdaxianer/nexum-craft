# Proposal

## Why

当前 Agent 只拿到工作区物理路径，无法稳定理解 `references`、`artifacts`、`git` 和 `other` 的职责，容易把文件写到根目录或写入不会进入版本管理的目录。工作区目录策略还散落在代码和产品文档中，无法保证每个会话都携带一致的规则。

## What Changes

- 增加独立的 `.txt` 会话系统提示词模板，固定描述工作区目录、写入规则、监控边界和排除目录。
- 增加目录注册表和模板渲染器，将工作区名称、ID、物理路径、项目类型、场景及目录规则动态注入每个新建会话。
- 将用户自定义会话提示词作为低优先级补充内容，不能覆盖平台内置目录和安全规则。
- 将 `references/`、`artifacts/`、`git/` 统一纳入监控、diff、checkpoint、平台版本和恢复；`other/` 保持可读写但完全不受管。
- 为 `git/` 增加平台默认排除规则，并合并项目 `.gitignore`，排除 `.git`、`target`、`node_modules`、构建产物和缓存。
- 更新工作区初始化、版本、恢复和 Runtime bridge 规范与 API/测试文档。

## Capabilities

### New Capabilities

- `platform/workspace-session-prompt`: 为工作区会话渲染并注入不可覆盖的内置目录系统提示词。

### Modified Capabilities

- `platform/workspace-versioning`: 将 `git` 纳入平台版本范围，并明确 `other` 与排除目录不参与版本。
- `platform/workspace-recovery`: 将 `git` 纳入异步持久化和恢复范围，排除生成物与 `other`。
- `workspace-resource-management`: 初始化并公开固定的 `other` 目录，统一声明工作区顶层目录边界。
- `platform/nexum-runtime-bridge`: 会话创建必须携带渲染后的内置系统提示词，用户提示词只能追加。

## Impact

- 后端工作区目录初始化、manifest/sync/diff/recovery 服务和 Nexum session gateway。
- 后端新增 classpath TXT 模板、目录注册表、渲染服务及会话上下文契约。
- OpenSpec workspace/runtime 规范、运行时协议文档和工作区操作文档。
- 前端无需自行拼接系统提示词；已有会话输入保持用户任务消息语义。
