# platform/nexum-runtime-bridge Specification

## Purpose
为 Delivery 提供可恢复的 Agent 会话边界，使每个交付轮次使用明确的模型运行，并通过 Nexum 的持久化消息、执行记录和有序事件继续工作，而不让前端自行重建会话状态。

## Requirements

### Requirement: A delivery round is bound to one Nexum Session

系统 SHALL 为每个交付轮次创建或恢复唯一的 Nexum Session，并保存轮次与 Session 的关联；同一轮次的刷新和重连不得创建新的会话。

#### Scenario: Create session for a new round
- **WHEN** 用户创建没有 Agent 会话的交付轮次
- **THEN** 系统使用当前轮次和工作区上下文创建 Nexum Session，保存关联并返回可连接的会话标识

#### Scenario: Resume existing session
- **WHEN** 用户重新打开已有交付轮次
- **THEN** 系统返回原 Nexum Session 的历史、状态和恢复信息，不创建第二个会话

### Requirement: Runtime instance uses an explicit selected model

系统 SHALL 在创建 Session 或向已有 Session 发送新的 prompt 前，将平台选定且已启用的模型配置从 Spring 受控同步到 Nexum Runtime；模型同步 SHALL 包含模型访问地址、模型标识、安全凭据、已保存的总上下文长度和最大输出 token 数；模型不存在、未启用或配置不完整时拒绝创建或继续执行。

#### Scenario: Instantiate runtime with selected model
- **WHEN** 交付服务为有效平台和工作区创建 Nexum Session
- **THEN** Spring 通过服务端模型同步协议写入模型访问地址、模型标识、总上下文长度、最大输出 token 数和安全凭据，后续 Session 使用已保存的模型快照

#### Scenario: Selected model is unavailable
- **WHEN** 平台没有可用的选定模型或模型探测状态不允许使用
- **THEN** 系统返回稳定的模型不可用错误，不创建半初始化 Session

#### Scenario: Continue an existing session after model credential rotation
- **WHEN** 平台模型凭据已经更新且用户向已有 Nexum Session 发送新的 prompt
- **THEN** Spring 重新同步当前模型配置后继续使用原 Session 标识，不创建第二个 Session，且历史消息和工作区保持不变

#### Scenario: Existing session model synchronization fails
- **WHEN** 向已有 Session 发送 prompt 前模型同步失败
- **THEN** 系统返回稳定的可重试 Runtime 错误，不转发 prompt，不删除、替换或错误标记原 Session

### Requirement: Runtime session creation carries platform workspace instructions

系统 SHALL 在服务端创建或恢复 Session 时，将渲染后的工作区内置系统提示词和项目快照 Prompt 以 Runtime 支持的 Session Prompt 字段传给 Runtime，并保留平台上下文和服务端工作区目录；浏览器不得直接决定系统提示词或物理路径。新建 Session 的请求 SHALL 强制携带 `goalMode: true`，客户端传入的 `goalMode: false` 不得关闭该模式。

#### Scenario: Create a session with built-in workspace instructions

- **WHEN** 平台为工作区创建 Nexum Session
- **THEN** Runtime 请求包含按平台规则渲染的内置目录提示词、项目模板 Prompt 追加内容、服务端生成的工作区目录和平台上下文，且使用 `sessionPrompt` 字段

#### Scenario: User prompt cannot replace platform rules

- **WHEN** 用户提供自定义会话提示词
- **THEN** Runtime 收到的组合提示词仍以平台内置规则和项目 Prompt 为优先，用户内容只能作为追加要求

#### Scenario: Every new session starts in Goal Mode

- **WHEN** 平台通过任意受控会话创建入口创建 Nexum Session，客户端未提供或提供 `goalMode: false`
- **THEN** 下游 Runtime 请求包含 `goalMode: true`，且客户端不能关闭该模式

### Requirement: Template skills are registered and enabled for the session

系统 SHALL 在会话可用前，将已安全解压的模板 Skill 目录作为 Session 私有 Skill 添加到目标 Session；模板 Skill 不得因为项目初始化而注册为 Runtime Global Skill。重复执行 SHALL 按 Skill 目录和 Session 幂等处理。

#### Scenario: Register and enable a template skill

- **WHEN** 项目快照包含一个有效 Skill 包且目标 Session 创建成功
- **THEN** 平台使用 Session Skill API 将该 Skill 的私有目录添加到目标 Session，Runtime 目标 Session 的 Skill 列表包含该 Skill 且状态为启用，Global Registry 不新增该模板 Skill

#### Scenario: Runtime registration fails

- **WHEN** Skill 目录无效、Session Skill 添加接口失败或会话初始化失败
- **THEN** 平台不将项目标记为成功初始化，返回稳定的 Runtime/Skill 失败结果，并允许后续重试补齐缺失步骤

#### Scenario: Reconcile an already registered skill

- **WHEN** 同一项目的重试请求再次处理已有会话绑定的模板 Skill
- **THEN** 系统复用现有 Session 绑定，不产生 Global 注册或重复私有副本，并最终确保 Skill 对当前 Session 处于启用状态

### Requirement: Runtime Skill requests use the current nexum-ai scope contract

系统 SHALL 使用 nexum-ai 当前的 Skill API 语义：Global 注册携带 `name` 与 Runtime 可读的 `path`，Global 注销按 Skill 名称执行，Session 私有 Skill 使用 Session Skill POST 接口添加。

#### Scenario: Register a global skill with name and path

- **WHEN** 平台执行 Skill 广场的全局引用
- **THEN** Runtime 收到包含 `name` 和绝对 `path` 的 Global 注册请求，不收到旧的 `address` 字段

#### Scenario: Add multiple session skills in one request

- **WHEN** 项目模板包含多个 Skill
- **THEN** 平台通过 Runtime 支持的批量 Session Skill 请求一次添加这些 Skill，且每个 Skill 都带有名称和私有目录路径

#### Scenario: Unregister a global skill by name

- **WHEN** 平台取消 Skill 广场的全局引用
- **THEN** Runtime 按 Skill 名称注销 Global Registry 中的对应 Skill，不删除平台对象存储中的 Skill 包

### Requirement: Chat Surface uses the Nexum protocol boundary

系统 SHALL 提供符合 Nexum Chat Protocol 的历史、状态、消息、权限交互和事件订阅能力，前端不得依赖本地内存重建 Agent 会话状态；跨路由重新进入 SHALL 复用已绑定的 Session 并从 Runtime 持久化边界恢复。聊天消息区 SHALL 允许用户稳定上滑查看历史，用户主动离开底部后，实时消息或消息布局变化不得把阅读位置强制拉回底部。

#### Scenario: Send message through the bound session
- **WHEN** 用户向当前轮次发送消息
- **THEN** 系统将消息提交到绑定 Session，并返回可观察的运行接受状态

#### Scenario: Load persisted message history
- **WHEN** 用户请求当前轮次的历史消息
- **THEN** 系统返回 Nexum 持久化的分页消息及快照标识

#### Scenario: Rehydrate after route switching
- **WHEN** 用户离开后重新进入同一个项目工作区会话或快速会话
- **THEN** 系统读取原绑定 Session 的状态和历史，不创建新的平台会话或 Runtime Session

#### Scenario: Scroll upward while new content arrives
- **WHEN** 用户在聊天消息区向上滚动离开底部，且 Runtime 同时追加消息或更新流式内容
- **THEN** 聊天消息区继续响应上滑并保持用户当前阅读位置，不出现上下往返跳动，也不自动回到底部

#### Scenario: Return to the bottom
- **WHEN** 用户主动滚回聊天消息区底部
- **THEN** Chat Surface 恢复跟随最新消息的行为，后续追加内容出现在可视区域底部

### Requirement: Ordered events can resume after reconnect

系统 SHALL 以有序事件序号提供当前 Session 的 SSE 事件流，并支持调用方从最后已确认序号继续订阅；事件、消息和执行状态必须存放在 Runtime 配置的 PostgreSQL 持久化边界内。平台侧 checkpoint 更新必须按平台和工作区原子地保持序号单调递增；已提交的 SSE 响应发生可恢复的 checkpoint 持久化失败时，不得再写入普通 JSON 错误。

#### Scenario: Subscribe from a sequence cursor
- **WHEN** 浏览器带 `afterSequence` 重新建立事件订阅
- **THEN** 系统只发送该序号之后的事件，并保持事件顺序

#### Scenario: Concurrent checkpoint updates

- **WHEN** 多个事件流请求为同一平台和 Session 并发确认事件序号，或重复确认已处理序号
- **THEN** 系统只保留最高已确认序号，较低或重复序号不回退状态，不因实体并发冲突终止事件流

#### Scenario: Checkpoint persistence fails after SSE response starts

- **WHEN** 事件流响应已经以 `text/event-stream` 提交后，平台 checkpoint 持久化发生可恢复失败
- **THEN** 系统继续转发当前事件流或安全关闭连接，不尝试将普通 JSON 错误写入已提交的 SSE 响应；客户端可使用最后已确认序号重新订阅

#### Scenario: Runtime restarts during a run
- **WHEN** Nexum Runtime 在 Agent 执行期间重启
- **THEN** 系统保留已持久化消息、执行状态和事件，恢复后允许轮次继续或进入可诊断失败状态

#### Scenario: Existing Session is missing from the Runtime persistence boundary
- **WHEN** 平台恢复已绑定 Session 时，Runtime 返回新版 `404 NEXUM_SESSION_NOT_FOUND` 或兼容旧版 `500 NEXUM_SESSION_UPDATE_FAILED`，且请求是绑定 Session 的提示词更新
- **THEN** 平台使用原工作区的模型、Prompt 和 Skill 上下文创建替代 Session，并原子更新该工作区绑定；并发恢复最终只保留一个有效绑定，无法提交的替代 Session 被清理

#### Scenario: Ordinary Runtime update failure does not rebuild a Session
- **WHEN** Runtime 返回非缺失会话错误，或更新请求不是绑定 Session 的提示词更新
- **THEN** 平台返回稳定的可重试 Runtime 错误，不创建替代 Session、不替换平台绑定

### Requirement: Nexum bridge URLs are absolute

系统 SHALL 将 Session 和 Delivery 的 Nexum bridge 地址解析为包含协议和 origin 的绝对 URL，再交给 Nexum client、Chat Protocol adapter 和 SSE 事件订阅器。

#### Scenario: Browser creates a session adapter

- **WHEN** 浏览器在当前 origin 下创建工作区 Session adapter
- **THEN** adapter 使用形如 `http://host/api/v1/.../nexum` 的绝对 URL，历史、状态、消息和事件订阅均可发起

#### Scenario: Browser reconnects to the event stream

- **WHEN** Nexum client 进行 SSE 重连或从 sequence cursor 恢复
- **THEN** URL 构造成功，不出现 `Failed to construct 'URL': Invalid URL`，并继续使用当前认证请求头

### Requirement: Runtime access is authorized by the Delivery boundary

系统 SHALL 在转发或处理 Nexum Session 操作前验证当前用户对平台、工作区和交付轮次的访问权限，不能仅凭 Session 标识授权。

#### Scenario: Authorized session access
- **WHEN** 当前用户拥有目标工作区和轮次访问权限
- **THEN** 系统允许其读取历史、发送消息、订阅事件及响应交互请求

#### Scenario: Session identifier is not owned by the caller
- **WHEN** 用户使用属于其他平台、工作区或轮次的 Session 标识
- **THEN** 系统拒绝请求且不返回 Session、消息或事件详情

### Requirement: Nexum permission interactions preserve platform authentication

系统 SHALL 让工作区 Session 和 Delivery Session 的 Nexum Chat Protocol 请求，包括 prompt、历史、状态、模型、事件订阅和权限策略读取与修改，复用当前平台 Access Token；当 Access Token 过期且 Refresh Cookie 仍有效时，客户端 SHALL 自动刷新凭证并仅重试原请求一次；浏览器不得在未携带平台身份时直接访问受保护的 Runtime bridge。

#### Scenario: Load permission mode for an authenticated session

- **WHEN** 已登录用户打开云端会话的权限设置
- **THEN** 权限策略请求通过当前平台 bridge 发出并携带 `Authorization: Bearer <ACCESS_TOKEN>`，成功读取当前权限模式，不显示“未认证”

#### Scenario: Apply permission mode for an authenticated session

- **WHEN** 已登录用户切换“每次询问”“智能审批”或“完全访问”
- **THEN** 查询、删除和创建权限策略的请求均携带当前平台 Access Token，并在成功后更新界面模式

#### Scenario: Expired access token is refreshed for Nexum requests

- **WHEN** Nexum 的 prompt、历史、状态、模型、事件订阅或权限策略请求因 Access Token 过期返回 401，且 Refresh Cookie 有效
- **THEN** 客户端通过现有 Refresh 接口轮换凭证，使用新的 Access Token 重试原请求一次，并继续当前 Nexum Session

#### Scenario: Refresh failure preserves a recoverable authentication error

- **WHEN** Nexum 请求返回 401 且 Refresh Cookie 已失效、被撤销或刷新失败
- **THEN** 客户端不无限重试、不创建新 Nexum Session，并将认证失败交给现有登录态清理和重新登录恢复路径

#### Scenario: Concurrent Nexum 401 responses share one refresh

- **WHEN** 多个 Nexum 请求同时因同一过期 Access Token 返回 401
- **THEN** 客户端只发起一次 Refresh 请求，所有请求等待同一刷新结果，并各自最多重试一次

#### Scenario: Chat surface waits for the authenticated adapter

- **WHEN** 工作区会话仍在恢复 Session binding 或创建带认证的 adapter
- **THEN** Chat Surface 不发起默认 `127.0.0.1:4097` Runtime 请求；adapter 准备完成后才加载历史、状态、模型和权限策略

### Requirement: Quick session Runtime access uses the platform session boundary

系统 SHALL 为独立快速会话提供 `/api/v1/sessions/{sessionId}/nexum/**` 同源代理；代理 SHALL 根据平台会话归属和 Runtime Session ID 校验请求，浏览器不得直接访问 Runtime 管理端口。

#### Scenario: Authorized quick session access

- **WHEN** 当前用户访问自己活动快速会话的历史、状态、消息或事件
- **THEN** Spring 通过服务端 Runtime 凭据转发请求，并只允许该会话的 Runtime Session ID

#### Scenario: Foreign or archived quick session access

- **WHEN** 用户访问其他用户会话，或对已归档会话发送 prompt、终端或文件写入请求
- **THEN** 平台拒绝请求，不返回会话内容或执行资源写操作

### Requirement: Quick session Fork preserves Runtime message history

系统 SHALL 通过 Runtime 提供的 Fork 能力创建新的 Runtime Session，并复制源会话的完整 canonical message history；目标会话 SHALL 使用新的工作目录和新的 Session ID。

#### Scenario: Fork a quick session

- **WHEN** 平台为活动快速会话调用 Fork
- **THEN** Runtime 返回独立 Session，目标 Session 可读取与源会话相同的历史消息，后续消息互不影响

### Requirement: Runtime can replace only personal Session Skills

系统 SHALL 通过受控 Runtime 边界对账目标 Session 的个人来源 Skill 集合；对账 SHALL 使用 Runtime 支持的 Session Skill 添加和停用接口，仅处理平台上一轮成功登记的个人 Skill，不得删除项目模板或其他来源 Skill。

#### Scenario: Personal Skill replacement removes stale entries
- **WHEN** 当前 Session 的个人 Skill 集合与用户个人库相比有已删除或改名的 Skill
- **THEN** 平台停用上一轮成功登记但不在当前集合中的个人 Skill，并添加当前集合，项目模板和其他来源 Skill 保持可用

#### Scenario: Empty personal library clears personal entries
- **WHEN** 用户个人库为空且 Session 存在平台上一轮登记的个人 Skill
- **THEN** 平台停用所有上一轮登记的个人 Skill，且不影响项目模板 Skill

### Requirement: Personal Session Skill synchronization is fingerprint guarded

系统 SHALL 为每个快速会话和项目工作区会话保存最近成功同步的个人 Skill 集合指纹及名称快照；进入或恢复活动会话时指纹一致 SHALL 跳过 Runtime 变更，指纹不一致 SHALL 执行个人来源对账，并且该对账不得阻塞已持久化历史、状态和任务进度的读取。

#### Scenario: Matching fingerprints skip Runtime mutation
- **WHEN** Session 保存的个人 Skill 指纹与当前用户个人库指纹一致
- **THEN** 平台不调用 Runtime 清理或注册接口，并继续提供当前会话

#### Scenario: Changed fingerprints trigger replacement
- **WHEN** Session 指纹为空或与当前个人库指纹不一致
- **THEN** 平台执行个人来源对账，并在成功后保存新的指纹和名称快照；对账期间仍可查看已持久化的会话内容

#### Scenario: Workspace session entry exposes synchronized personal Skills
- **WHEN** 用户打开一个可访问的活动项目工作区会话，且个人 Skill 同步成功
- **THEN** 当前会话的 Skill 建议同时包含当前用户个人 Skill 与已有全局/项目 Skill

### Requirement: Failed personal synchronization remains retryable

系统 SHALL 仅在个人 Skill 对账、工作区清理和状态持久化前置步骤完整成功后更新 Session 指纹与名称快照；Runtime 操作或本地清理失败时 SHALL 保留旧状态并返回稳定可重试错误，且不得阻止用户查看已有历史或已接受任务的进度。

#### Scenario: Runtime failure does not acknowledge the new version
- **WHEN** 个人 Skill 添加或停用请求被 Runtime 拒绝或超时
- **THEN** 平台不记录新指纹或名称快照，下一次进入会话仍会尝试同步

#### Scenario: Repeated synchronization is idempotent
- **WHEN** 同一 Session 并发或重复执行相同个人 Skill 指纹同步
- **THEN** 最终只保留该指纹对应的个人 Skill 集合，不产生重复启用或版本回退

#### Scenario: Workspace synchronization failure keeps chat recoverable
- **WHEN** 项目工作区会话的个人 Skill 同步失败
- **THEN** 页面保留已加载的聊天历史和会话上下文，显示稳定错误并提供重试入口；不得伪造已同步状态或取消 Runtime 中已经运行的任务

### Requirement: Workspace personal Skill synchronization is tenant-scoped

项目工作区个人 Skill 同步 SHALL 只允许当前已认证用户访问其当前平台下的目标工作区会话，并 SHALL 使用服务端解析的工作区目录，禁止调用方提交 Runtime Session ID、物理路径或个人 Skill 列表覆盖服务端状态。

#### Scenario: Authorized workspace synchronization
- **WHEN** 已认证用户请求同步自己当前平台下的活动项目工作区会话
- **THEN** 平台按工作区绑定的 Runtime Session 和服务端工作区目录同步当前用户个人库，并返回同步指纹结果

#### Scenario: Foreign workspace synchronization is rejected
- **WHEN** 用户请求其他平台、其他工作区或已归档工作区的个人 Skill 同步
- **THEN** 平台返回稳定的未找到、无权限或归档错误，不调用 Runtime 且不改变任何个人 Skill 快照

#### Scenario: Empty personal library clears only personal entries
- **WHEN** 当前用户个人库为空且项目工作区会话存在上一轮平台登记的个人 Skill
- **THEN** 平台停用上一轮个人 Skill，保留项目模板和其他来源 Skill，并记录空集合对应的新指纹

### Requirement: Chat Surface can read the Runtime model catalog through the bridge

系统 SHALL 允许已授权的工作区、快速会话和交付会话读取 Runtime 提供的模型目录，以便 Chat Surface 展示 LLM 与多模态模型池；模型目录读取不得绕过平台认证、租户隔离或会话归属校验。

#### Scenario: Authorized workspace reads model catalog
- **WHEN** 已登录用户打开仍处于活动状态的工作区会话，Chat Surface 请求 Runtime 模型目录
- **THEN** 工作区 bridge 转发允许的只读模型目录请求，Chat Surface 收到可用于模型选择的模型池

#### Scenario: Authorized quick session reads model catalog
- **WHEN** 已登录用户打开自己拥有的活动快速会话，Chat Surface 请求 Runtime 模型目录
- **THEN** 快速会话 bridge 转发允许的只读模型目录请求，并保持当前会话的 Runtime 访问边界

#### Scenario: Unauthorized model catalog path is rejected
- **WHEN** 请求使用未列入 bridge 白名单的 Runtime 模型路径或不属于当前资源的会话标识
- **THEN** 平台在调用 Runtime 前拒绝请求，不返回模型目录或其他 Runtime 资源内容

### Requirement: Chat Surface can persist a selected Session model pair

系统 SHALL 允许已授权的活动会话通过 Nexum Session 模型接口更新 LLM 和可选多模态模型绑定；更新请求必须只作用于当前会话，并复用现有平台身份和 Runtime 会话归属校验。

#### Scenario: User switches the LLM model
- **WHEN** 用户在模型选择器中选择另一个可用 LLM 模型
- **THEN** bridge 将模型绑定更新发送到当前 Runtime Session，成功后后续运行使用新选择

#### Scenario: User switches the multimodal model
- **WHEN** 用户在模型选择器中选择或清除多模态模型
- **THEN** bridge 只更新当前 Runtime Session 的多模态绑定，并保留 LLM 绑定不变

### Requirement: Goal mode automatically allows permission requests

Runtime SHALL 在目标模式下自动允许当前 Session 的权限请求，包括需要明确授权的工作空间外资源请求，且不得为这些请求创建待审批交互。

#### Scenario: Goal mode allows an ordinary permission request

- **WHEN** 目标模式 Session 发起未命中 allow 策略的工具请求
- **THEN** Runtime 返回 `allow` 并继续工具执行，不等待前端权限回复

#### Scenario: Goal mode allows access outside the workspace

- **WHEN** 目标模式 Session 发起被标记为需要明确授权的工作空间外资源请求
- **THEN** Runtime 返回 `allow` 并继续工具执行，不创建权限询问

### Requirement: Goal mode preserves explicit deny and normal mode behavior

Runtime SHALL 在目标模式自动放行前优先执行明确 `deny` 策略；非目标模式 SHALL 保持既有权限策略命中和未命中时的询问行为。

#### Scenario: Explicit deny wins in goal mode

- **WHEN** 目标模式 Session 的请求命中明确 `deny` 策略
- **THEN** Runtime 返回 `deny`，不得因目标模式改为允许

#### Scenario: Non-goal mode delegates to the existing broker

- **WHEN** 非目标模式 Session 发起未命中 deny 或 allow 的权限请求
- **THEN** Runtime 继续交给现有权限 Broker 处理，并保留待审批流程

### Requirement: Runtime pins nexum-ai 1.4.0 and preserves explicit deny on goal activation

Runtime 与前端 SHALL 精确锁定 `nexum-ai` 版本为 `1.4.0`；目标模式权限 Broker 在评估请求及激活目标模式结算既有待审批请求时，SHALL 优先执行显式 `deny` 策略，仅对未命中 `deny` 的请求放行，并容忍并发已结算的重复回复。

#### Scenario: Runtime and frontend lock nexum-ai 1.4.0
- **WHEN** 检查 `nexum-runtime/package.json` 与 `frontend/package.json` 的依赖声明
- **THEN** 两者的 `nexum-ai` 均精确为 `1.4.0`

#### Scenario: Activating goal mode denies explicitly denied pending requests
- **WHEN** 目标模式激活且该 Session 存在命中显式 `deny` 策略与其他未命中 `deny` 策略的 pending 权限请求
- **THEN** 命中 `deny` 的请求以 `deny` 结算，其余请求以 `allow_once` 结算

#### Scenario: Concurrently settled permission request does not fail activation
- **WHEN** `activateGoalMode` 回复某 pending 请求时收到 `code` 为 `not_found` 的 `NexumPermissionError`
- **THEN** 忽略该条并发冲突并继续结算其余请求

### Requirement: Runtime configures a bounded model-backed goal verifier

Runtime SHALL 注入基于当前默认模型配置的 `goalVerifier`，不得依赖启动时固定的临时模型实例；验收器 SHALL 根据目标、成功条件与有界截断的执行消息输出模型验收结论，模型调用超时或输出非法 JSON 时 SHALL 返回 `incomplete` 且 `recoverable: true` 的有界恢复结果，调用方取消时 SHALL 原样抛出异常。

#### Scenario: Goal verifier passes verified goal
- **WHEN** 当前模型配置可用且模型输出合法 JSON 且 `status` 为 `passed`
- **THEN** 验收器返回 `status: "passed"` 与清洗后的摘要和证据

#### Scenario: Malformed verifier output recovers with bound
- **WHEN** 模型输出无法解析为合法验收 JSON 或发生非取消类调用错误
- **THEN** 验收器返回 `status: "incomplete"` 且 `recoverable: true` 的结果，交由上游最大恢复次数兜底

#### Scenario: Caller cancellation is never converted to incomplete
- **WHEN** 验收请求的外部 `AbortSignal` 已取消
- **THEN** 验收器抛出取消异常，不返回 `incomplete`

### Requirement: Bridge and adapters support interaction and attachment limit reads

Runtime Server SHALL 将既有 `NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES` 映射为单文件上限 `attachmentMaxFileBytes` 且不新增环境变量；Spring 桥接 SHALL 允许 `GET /api/experimental/nexum/attachment-limits` 并继续拒绝非 GET 方法，会话级 `interactions` 请求 SHALL 通过既有会话归属校验转发；前端适配器包装器 SHALL 保留 `loadInteractions` 与 `loadAttachmentLimits`。

#### Scenario: Attachment limits metadata path is GET-only allowed
- **WHEN** 调用 `NexumRuntimePathPolicy.isReadOnlyMetadataPath` 校验 `/api/experimental/nexum/attachment-limits`
- **THEN** `GET` 返回 true，`POST` 返回 false

#### Scenario: Wrapped adapter exposes protocol extensions
- **WHEN** 会话包装适配器被调用 `loadInteractions(sessionID)` 或 `loadAttachmentLimits()`
- **THEN** 调用透传到基础适配器对应方法并返回原始结果

### Requirement: Chat surface uses native composer sizing in focus drawer

会话聚焦抽屉及主会话页 SHALL 复用同一原生 `AgentChatSurface` 组件且不写死 textarea 高度覆盖，使 ChatSurface 1.3.0 原生 `--nexum-chat-composer-height`（默认 96px）与轮播提示样式生效。

#### Scenario: Focus drawer renders native composer height
- **WHEN** 打开会话聚焦抽屉并测量原生聊天输入框的计算高度
- **THEN** 输入框高度不受旧 38px 覆盖限制，默认处于 90 至 104 像素区间

### Requirement: Personal Session Skill synchronization is user-version guarded

系统 SHALL 为快速会话和项目工作区会话保存最近一次成功同步的个人 Skill 用户版本；进入会话时 SHALL 读取当前用户版本并与会话版本比较。版本相同时 SHALL 不调用文件物化或 Runtime 变更接口；版本不同时 SHALL 使用同一版本快照执行个人来源对账。

#### Scenario: Matching user versions skip Runtime mutation
- **WHEN** 会话已保存的个人 Skill 版本等于当前用户版本
- **THEN** 同步接口快速返回 `changed=false`，不调用 Runtime 清理、注册或替换接口

#### Scenario: Different user versions trigger replacement
- **WHEN** 会话版本为空或小于当前用户版本
- **THEN** 平台在事务外完成个人 Skill 物化和 Runtime 对账，并在成功后保存当前用户版本、fingerprint 和名称快照

### Requirement: Personal Skill synchronization does not hold database locks across external calls

系统 SHALL 将个人 Skill 同步拆为短读事务、事务外文件/Runtime 操作和短写事务；Runtime 调用、文件物化和清理期间 SHALL NOT 持有会话或工作区绑定的数据库写锁。

#### Scenario: Runtime timeout leaves session metadata retryable
- **WHEN** Runtime 对账超时或失败
- **THEN** 会话不记录新的用户版本、fingerprint 或名称快照，接口返回稳定可重试错误，后续请求仍能重新同步

#### Scenario: Skill changes during synchronization are not acknowledged as current
- **WHEN** 用户版本在事务外同步期间递增
- **THEN** 短写事务拒绝把旧快照记录为当前版本，并要求下一次同步使用新版本

### Requirement: Personal synchronization response exposes the confirmed user version

同步响应 SHALL 返回 `skillVersion` 和现有 `fingerprint`；只有短写事务确认成功的版本才能作为已同步版本返回。

#### Scenario: Successful synchronization returns the confirmed version
- **WHEN** 事务外 Runtime 对账成功且短写事务确认用户版本未变化
- **THEN** 响应返回该用户版本、当前 fingerprint 和 `changed=true`

### Requirement: Frontend consumers distinguish non-final goal recovery from terminal outcomes

前端监控 Hub、运行完成系统通知与交付物事件消费 SHALL 将 `session.recovery.pending`、`run.settled`（`result="recovery_waiting"`）以及带 `recovery="goal_mode"` 的 `run.failed`/`run.timeout` 视为非最终恢复信号；对紧随恢复信号、同一 `runID` 且不携带 `recovery` 字段的 `run.settled` 失败也 SHALL 按非最终恢复处理。前端 SHALL 将 `session.recovery.pending` 及上述非最终失败事件后的监控状态投影为 `RUNNING`、保持后台事件订阅不中断、不发送失败系统通知且不提前结束交付物消费；对 `reason="unrecoverable_failure"` 的 `goal_supervisor` 失败及后续真正终态事件 SHALL 按真实终态处理。

#### Scenario: Goal supervisor recovery keeps monitor stream alive and status running
- **WHEN** 后台监控流收到 `session.recovery.pending`（`recovery="goal_supervisor"`）与 `run.settled`（`result="recovery_waiting"`）后继续收到同一 Session 的事件
- **THEN** 监控补丁状态保持 `RUNNING`、该后台流不被主动关闭，直到收到真正终态事件才结束

#### Scenario: Goal mode transient failure sequence does not emit premature failure notification or completion status
- **WHEN** 同一 `runID` 依次出现 `run.failed`（`recovery="goal_mode"`）、`session.recovery.pending`、`run.settled`（`result="failed"`）并在恢复后成功完成
- **THEN** 恢复阶段不发送失败系统通知、监控状态不误判为 `FAILED` 或 `COMPLETED`，最终成功只发送一次完成通知

#### Scenario: Unrecoverable goal supervisor failure remains terminal
- **WHEN** 收到携带 `recovery="goal_supervisor"` 与 `reason="unrecoverable_failure"` 的 `run.failed`、`session.failed` 与 `run.settled`
- **THEN** 监控 Hub 将状态投影为 `FAILED` 并结束该后台流，完成通知在已存在活动运行时按失败收口

### Requirement: Runtime downstream authentication failures use a separate error boundary

平台 SHALL 将 Runtime 下游的鉴权失败与平台用户会话鉴权失败区分返回；下游失败不得伪装成浏览器平台 Access Token 失效。

#### Scenario: Runtime rejects the bridge service token
- **WHEN** 已认证用户访问合法的会话 bridge，且 Runtime 因服务令牌缺失、错误或失效返回 401 或 403
- **THEN** 平台返回稳定的 Runtime 上游错误及 traceId，不触发浏览器的全局登录态清理

#### Scenario: Platform user token is invalid
- **WHEN** 浏览器访问受保护 bridge 时平台用户 Access Token 无效，且请求尚未进入 Runtime 转发
- **THEN** 平台返回平台认证错误，客户端可按现有刷新失败流程清理登录态并回到登录页

#### Scenario: Runtime is unavailable
- **WHEN** Runtime bridge 连接失败、超时或返回未预期的上游错误
- **THEN** 平台返回稳定、可重试的 Runtime 错误，不返回原始上游响应、令牌或内部异常详情
