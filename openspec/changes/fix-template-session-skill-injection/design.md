# Design

## Context

现有后端已经从项目快照读取 Prompt 和 Skill，并把 Skill ZIP 解压到工作区；但 Runtime 的创建接口只识别 `sessionPrompt`，当前 Gateway 发送的 `systemPrompt` 会被忽略。Skill 解压器也没有连接 Runtime Skill Registry 和 Session Skill Binding。项目创建和首次进入工作区分别持有会话创建逻辑，容易出现一条路径修复、另一条路径继续漏能力的问题。

## Goals / Non-Goals

**Goals:**

- 让工作区内置规则、项目模板 Prompt 和用户补充按既有优先级组合，并通过 Runtime 的 `sessionPrompt` 生效。
- 将项目快照 Skill 解压、注册、绑定和启用串成一个可重试、幂等的会话初始化流程。
- 覆盖新建会话、已有会话恢复、失败重试、无 Skill 和多 Skill 场景。
- 保持平台 Prompt/Skill 快照隔离，不重新读取源模板当前版本。

**Non-Goals:**

- 不新增前端路由或改变 Skill 管理页面。
- 不改变 Runtime 的语言 Prompt Profile、Skill 包校验规则或数据库表结构。
- 不把 Skill 文件复制回 Git worktree；继续使用平台运行时工作区目录。
- 不修复与本链路无关的 SessionBinding 乐观锁冲突。

## Decisions

### 1. 后端适配 Runtime 正确的会话 Prompt 字段

`HttpNexumSessionGateway` 创建会话时发送 `sessionPrompt`，而不是 `systemPrompt`。内置工作区提示词和项目模板 Prompt 仍由 `WorkspaceSessionPromptRenderer` 组合；Runtime 自己维护的语言规则继续由 `promptProfile` 提供。已有会话通过 Runtime 的 Session 更新接口同步正确的 `sessionPrompt`，避免修复后重用旧会话时继续丢失模板 Prompt。

备选方案是修改 Runtime 接受 `systemPrompt` 别名，但这会掩盖平台调用错误，并让 Runtime 承担平台层字段兼容，不采用。

### 2. Skill 注册与会话启用由专用 Runtime Gateway 负责

新增内部 Skill Runtime Gateway，封装以下受认证的 Runtime 调用：

- `POST /api/nexum/skills/register`，以解压后的 Skill 目录绝对路径注册并取得稳定 Skill ID；
- `PUT /api/nexum/session/{sessionId}/skills/{skillId}`，幂等启用 Skill；
- Runtime 注册接口按规范化目录地址幂等复用已有 Skill，Session Skill PUT 按 Session/Skill ID 幂等启用；因此重试直接重复注册和启用即可完成对账，不依赖额外的列表读取。

文件系统解压器只负责安全落盘并返回已生成目录，避免把 HTTP、副作用和 ZIP 安全边界混在一起。注册地址使用服务端计算的工作区路径，不接受浏览器输入。

### 3. 统一项目创建与工作区恢复编排

抽取共享的模板会话编排服务，输入为已授权项目/工作区上下文和项目快照，执行顺序为：

1. 从项目快照读取不可变 Prompt/Skill 版本；
2. 安全解压 Skill 到工作区 `.nexum/skills/<skill>/`；
3. 注册所有解压目录；
4. 新会话使用组合后的 `sessionPrompt` 创建，已有会话使用更新接口同步 Prompt；
5. 将所有注册 Skill 绑定并启用到目标会话；
6. 全部成功后才写入或确认平台 SessionBinding，并将项目 Provisioning 标记为成功。

项目数据库事务不能回滚 Runtime 的外部副作用，因此失败时保留可重试状态；下一次执行按同一目录地址和同一 Session/Skill ID 重复执行幂等操作，复用既有 Runtime 资源，补齐未完成步骤，不创建重复注册或绑定。

### 4. 错误和可观测性

Runtime HTTP 调用沿用现有 Gateway 的超时、稳定错误映射和安全日志边界；正常调用只记录 DEBUG 的目标、耗时和结果，失败/超时记录 WARN 的平台、项目、工作区和会话标识，不记录 Prompt 正文、ZIP 内容、令牌或物理路径中的敏感信息。任一注册或启用失败都阻止项目进入成功状态，并保留原始异常用于内部诊断。

## Risks / Trade-offs

- [Runtime 已有注册或绑定] → 以目录地址和 Session/Skill ID 做幂等复用，重试只补缺失状态。
- [会话创建成功但后续 Skill 启用失败] → Provisioning 不标记成功；重试复用已有 Session，并继续完成注册/启用。
- [已有旧会话保存了错误 Prompt] → 恢复路径显式调用 Session 更新接口，覆盖为正确的组合 Session Prompt。
- [多个 Skill 中部分注册成功] → 保留已成功的 Runtime 资源，下一次按快照逐项对账；不做不可逆删除，避免误删其他会话可能使用的注册资源。
- [Runtime API 契约变化] → Gateway 通过专用测试锁定 `sessionPrompt`、注册和 PUT 启用方法；失败映射为稳定的 Delivery Runtime 不可用错误。

## Migration Plan

无需数据库迁移。部署后新建项目和重试项目会在会话成功前完成 Prompt/Skill 对账；已存在但尚未归档的项目在首次进入工作区时执行同样的恢复编排。回滚代码不会删除 Runtime 已注册资源，旧会话仍可继续运行。
