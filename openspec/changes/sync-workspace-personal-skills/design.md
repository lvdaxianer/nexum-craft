# Design

## Context

项目工作区会话使用 `SessionBinding` 和 `/api/v1/workspaces/{workspaceId}/session/nexum` 代理，个人 Skill 同步目前只覆盖快速会话。快速会话已经具备指纹、名称快照、受控物化和 Runtime 对账实现；工作区绑定没有保存个人 Skill 同步状态，因此无法安全清理旧个人来源，也无法在聊天挂载前确认同步成功。详见 `proposal.md` 与 `specs/platform/nexum-runtime-bridge/spec.md`。

## Goals / Non-Goals

**Goals:**

- 让项目工作区会话复用快速会话的个人 Skill 对账语义。
- 只使用服务端解析的工作区、Runtime Session 和当前用户个人库。
- 保证重复进入、空个人库、Runtime 失败和前端重试都可验证、可恢复。
- 在个人 Skill 同步完成前阻止 Chat Surface 发起会话请求。

**Non-Goals:**

- 不改变个人 Skill 上传、加入、移除或公共 Skill 全局引用规则。
- 不改变项目模板 Skill 的注册方式，也不把个人 Skill 注册为 Runtime Global Skill。
- 不新增客户端可提交的 Skill 列表、物理路径或 Runtime Session ID 参数。

## Decisions

### 1. 抽取共享的 Runtime 对账协调器

将现有快速会话同步中的“读取个人库、计算指纹、物化 Skill、替换 Runtime 个人来源、清理旧目录”抽取为共享协调器。快速会话和工作区会话服务只负责资源授权、工作区路径解析、聚合根状态持久化；共享协调器返回同步结果，只有所有外部和本地步骤成功后调用方才更新聚合根快照。

选择共享协调器而不是复制一套工作区同步逻辑，是为了保证两类会话对空集合、过期 Skill、Runtime 失败和指纹命中使用同一套行为。继续使用现有 `NexumSkillGateway.replacePersonalSessionSkills`，避免触碰项目模板来源。

### 2. 在工作区绑定保存同步快照

为 `nexum_session_bindings` 增加可向后兼容的个人 Skill 指纹和名称快照字段；旧绑定使用空指纹和空名称集合，第一次进入时自然触发完整同步。同步接口按平台和工作区查找绑定，并使用写锁串行化同一绑定的同步，沿用快速会话已有的并发保护模式。

工作区路径由服务端通过 `WorkspacePathBoundary` 根据绑定的项目 ID、工作区 ID 和平台根目录解析，调用方不能覆盖。归档或无权工作区在 Runtime 调用前被拒绝。

### 3. 同步接口放在工作区会话资源下

新增 `POST /api/v1/workspaces/{workspaceId}/session/personal-skills/sync`，使用工作区专用响应 DTO 返回工作区标识、指纹和是否发生变更。该路径与现有工作区 Session Binding 资源保持一致，前端只传 workspace ID，不暴露 Runtime 管理地址。

### 4. 前端先同步再挂载聊天

`SessionWorkbenchPage` 恢复绑定后先调用同步接口；同步中显示可感知的状态，同步失败保留工作区上下文并显示现有统一的重试文案，成功后才创建 adapter 并挂载 `AgentChatSurface`。工作区切换通过请求序列号忽略旧响应，重试复用同一加载流程并禁止重复请求。

### 5. 测试以边界和用户路径为主

后端覆盖授权边界、指纹命中、空集合清理、Runtime 失败不落快照和重复同步；前端覆盖同步成功才挂载 Chat Surface、同步失败显示重试、重试成功恢复聊天和工作区切换不接受旧响应。API 文档更新现有 `apis/session-management.md`，不创建接口级独立文档。

## Risks / Trade-offs

- [Runtime 调用失败] → 共享协调器在更新快照前完成 Runtime 和目录清理，失败时保留旧快照并让前端重试。
- [旧 SessionBinding 缺少新字段] → 迁移使用空指纹和空名称默认值，旧绑定首次进入自动补齐。
- [同步请求较慢] → 页面只阻塞 Chat Surface，不冻结终端、编辑器和工作区导航；同步状态使用 `role=status`/`aria-live` 告知用户。
- [并发进入同一工作区] → 绑定级写锁串行化同步；指纹命中路径不调用 Runtime，降低重复进入成本。
- [前端请求先后顺序错乱] → 沿用 `sessionRequestSerial`，工作区变化时清空旧同步状态，旧请求只能丢弃结果。

## Migration Plan

1. 先应用新增 nullable/默认兼容列，旧服务版本仍可读写现有绑定。
2. 部署后端同步接口和共享协调器，再部署前端等待同步的工作区会话入口。
3. 用户首次进入每个既有工作区会话时完成一次个人 Skill 物化和 Runtime 对账；之后由指纹短路。
4. 回滚应用代码时保留新增列；旧版本忽略这些列，不删除已物化目录，后续再次部署新版本会继续按指纹对账。
