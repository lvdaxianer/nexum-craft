# Proposal

## Why

项目创建与工作区 Fork 当前没有统一表达 Git 分支：新建 Git 项目把初始分支固定为 `main`，Fork 的 Mock 与后端对分支处理也不一致，非 Git 工作区还可能被带入无意义的分支字段。用户无法在 Fork 时确认目标分支，也无法让会话按选定分支完成代码准备。

## What Changes

- Git 项目创建页增加初始分支字段，默认 `main`；普通文件夹和空白探索不展示、不提交分支。
- 新增 Git 工作区远程分支查询能力，基于工作区 `git/` 目录读取远程分支，并过滤 HEAD 指针等非分支项。
- Git 工作区 Fork 使用分支下拉列表，查询失败时保留当前分支作为降级选项并允许重试；非 Git Fork 不展示分支选择。
- Fork 创建会话后，由平台自动发送 Clone/Checkout 初始消息，由模型在受控工作区工具中完成代码准备；平台保留路径、分支、权限和命令边界。
- 统一真实后端与 Mock 的分支字段、错误、加载和默认行为，并补齐接口、领域和交互测试。

## Capabilities

### New Capabilities

- `platform/workspace-git-branch-selection`: 为 Git 工作区读取远程分支、选择 Fork 分支并传递分支上下文。
- `platform/session-source-preparation`: Fork 会话启动时注入 Clone/Checkout 初始任务，并让模型在受控工作区中执行来源准备。

### Modified Capabilities

- `platform/scenario-project-creation`: Git 项目初始工作区分支可由创建请求指定，非 Git 项目不使用分支。
- `platform/workspace-session-prompt`: 会话初始化消息可携带平台生成的来源准备任务，且不扩大既有工作区安全边界。

## Impact

- 前端项目创建页、工作区 Fork 对话框、工作区 API/store、Mock handlers 及相关单元测试。
- 后端项目 provision DTO/service、工作区 Controller/DTO/service、Git 分支读取与受控命令执行边界、Controller 测试。
- 新增/更新 `apis/project-management.md`、`apis/workspace-management.md` 与相关 OpenSpec 规格；不引入新的第三方依赖。
