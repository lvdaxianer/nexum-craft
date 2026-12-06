# Design

## Context

工作区目录由平台创建，Runtime 只接收工作区路径和平台上下文。模型缺少目录语义时，容易将业务文件写入根目录或 `other/`，也无法理解哪些内容会进入平台版本和恢复点。固定说明必须独立于代码发布，动态路径必须由服务端生成，且用户提示词不得覆盖平台边界。

## Architecture

### 1. Directory catalog

新增 `WorkspaceDirectoryCatalog`，以不可变 `WorkspaceDirectoryDefinition` 列表描述固定目录：

- `references/`、`artifacts/`、`git/`：`managed=true`、`versioned=true`、`recoverable=true`；
- `other/`：`managed=false`、`versioned=false`、`recoverable=false`；
- `git/` 的默认 ignore 规则独立于目录定义，并与项目 `.gitignore` 合并。

版本、同步、恢复和提示词都从目录注册表读取受管 scope，避免继续各自维护 `references/artifacts` 常量。未知顶层目录默认不受管。`git/.git` 与生成目录通过统一排除器过滤，不能进入 manifest 或 checkpoint。

### 2. Text template and renderer

新增 `backend/src/main/resources/prompts/workspace-session-system.txt`。模板只包含固定中文规则和有限占位符：`workspaceName`、`workspaceId`、`workspacePath`、`projectType`、`scenario`、`directoryRules`、`ignoreRules`。

新增 `WorkspaceSessionPromptRenderer`：从 classpath 读取模板，校验占位符白名单，填充服务端工作区实体和目录注册表，拒绝缺失动态值或残留占位符。物理路径只来自后端 `WorkspaceConfiguration`，不接受浏览器路径。

### 3. Prompt composition

新增 `WorkspaceSessionPrompt` 或等价值对象表达 `builtInPrompt` 与可选 `customPrompt`。组合顺序固定为：平台安全边界 → 内置目录规则 → 用户自定义补充 → 普通用户消息。用户提示词只在会话创建请求的受控字段中作为补充，不能替换内置内容。

`HttpNexumSessionGateway` 创建 Runtime Session 时发送渲染后的系统提示词字段，并把目录/平台元数据继续放入 `extensionContext`。Runtime bridge 文档同步声明该字段；若 Runtime 只接受单一 instructions 字段，由 adapter 在平台侧完成同一组合后发送，不能让浏览器直接注入系统级字段。

### 4. Managed scope integration

工作区初始化始终创建 `other/`；Git 项目创建 `git/`。manifest builder、sync service、diff service、restore/recovery service 使用目录注册表返回 `references`、`artifacts`、`git`，并在读取文件时统一应用排除器。版本号仍按 scope 独立递增，`other` 和排除路径不会触发 outbox、checkpoint 或版本生成。

## Error handling and safety

- 模板不可读、占位符未解析或目录注册定义非法时，拒绝创建会话并返回稳定 Runtime unavailable/configuration error，不创建半初始化会话。
- 任何路径先经过现有 `WorkspacePathBoundary`，动态路径只从数据库工作区实体解析。
- 用户自定义提示词做长度和空值归一化，并以补充段落注入；不得在日志中打印完整提示词或 API 凭据。
- `.gitignore` 解析失败不扩大受管范围；至少保留平台默认排除规则，并将解析失败作为可诊断的非致命状态。

## Verification

- renderer 单测验证模板加载、动态变量、目录列表、ignore 列表和残留占位符拒绝。
- gateway contract test 验证 Runtime payload 带系统提示词，且内置段落位于用户提示词之前。
- workspace layout/path tests 验证 `other/` 创建、git ignore 过滤和未知目录不受管。
- version/sync/recovery tests 验证 git 文件进入 manifest/checkpoint/diff/recovery，other 和排除目录不进入。
- 全量后端测试、前端 unit/typecheck/build、OpenSpec strict validation 和 `git diff --check`。
