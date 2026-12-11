# Proposal

## Why

场景模板创建的项目虽然已经保存了 Prompt/Skill 快照并把 Skill 包解压到工作区，但会话初始化没有把模板 Prompt 传给 Runtime，也没有把解压后的 Skill 注册并绑定到会话。结果是会话只获得默认语言规则，模板声明的工作方式和能力均不可用。

Runtime 创建接口实际使用 `sessionPrompt` 字段，当前后端错误发送 `systemPrompt`；Skill 资源也停留在文件系统层，没有完成 Runtime 的注册和会话启用。需要修复这条跨服务初始化链路，并保证重试、恢复和多 Skill 场景不会产生重复绑定或半初始化状态。

## What Changes

- 将场景模板渲染后的完整工作区提示词通过 Runtime 的 `sessionPrompt` 注入当前会话，保留 Runtime 默认平台语言提示词。
- 在 Skill 包安全解压后，通过 Runtime Skill Registry 注册每个 Skill 目录，并在会话创建后自动绑定、启用到当前会话。
- 统一项目创建、失败重试和首次进入工作区的会话初始化路径，确保都使用项目创建时固化的 Prompt/Skill 快照。
- 为无 Skill 模板、自定义组合、多个 Skill、重复重试和 Runtime 部分失败增加幂等与可重试验证。

## Capabilities

### New Capabilities

<!-- 本变更修改既有平台能力，不新增独立能力。 -->

### Modified Capabilities

- `platform/scenario-project-creation`: 模板 Prompt/Skill 快照必须在项目会话创建、重试和恢复时分别注入为 Session Prompt、注册到 Runtime 并启用到当前会话。
- `platform/nexum-runtime-bridge`: Runtime 桥接必须使用 `sessionPrompt` 创建会话，并支持模板 Skill 的注册与会话绑定，且重复调用保持幂等。
- `platform/workspace-session-prompt`: 内置工作区规则和项目模板 Prompt 必须以 Runtime 支持的会话提示词字段传输，并维持平台规则优先、项目 Prompt 追加的顺序。

## Impact

影响 Spring 后端的 Runtime HTTP Gateway、项目 Provisioning、工作区 Session Binding、Skill 工作区解压编排及其测试；影响 Runtime 的既有 HTTP 合约调用方式，但不新增对外平台 Controller 路由。Runtime 数据库中的 Skill 注册记录和 Session Skill Binding 将成为会话初始化后的可验证状态。无模板 Skill 的项目和自定义组合流程保持不变。
