# Design

## Context

快速会话和项目工作区会话都通过平台控制的 Nexum Session 访问工作区文件；平台已经有工作区归属校验、规范化文件读取和 Runtime bridge，但没有文章共享记录或匿名文章读取边界。详见 `proposal.md` 与 `specs/platform/session-article-sharing/spec.md`。

## Goals / Non-Goals

**Goals:**

- 用同一套共享领域支持 quick session 和 workspace session。
- 以发布时 Markdown 快照作为公开内容，使用随机 bearer token 并支持撤销/过期。
- 让 Agent 通过受控 tool 发布当前工作区内的 Markdown 文件，并只在明确分享意图下执行。
- 提供授权的共享管理 API、匿名公开读取 API、公开预览路由和右侧懒加载共享抽屉。
- 在文件路径、租户/会话归属、重复请求、稳定错误和公开渲染方面保持安全可恢复。

**Non-Goals:**

- 不把整个工作区、会话历史或附件目录公开。
- 不让公开链接跟随磁盘文件实时变化。
- 不实现团队级共享、密码保护、评论、搜索引擎优化或多格式二进制预览。
- 不在 Agent 写文件、普通预览或任务完成时自动创建共享记录。

## Decisions

### 1. 统一共享聚合，显式区分会话作用域

新增 `article_share` 聚合，使用 `scope_type`（quick session / workspace session）和 `scope_id` 绑定当前平台会话，同时保存 workspace/project 关联、source path、title、content snapshot、content hash、token digest、status、expiresAt、actor 和审计时间。共享管理服务先解析并校验 scope，再执行列表、发布或撤销，避免两个会话入口各自复制权限逻辑。

候选方案是分别在 quick-session 和 workspace 表中添加 share 字段；该方案会让撤销、分页、公开读取和 Runtime tool 出现两套边界，拒绝采用。

### 2. 发布时复制快照，不公开工作区物理路径

发布服务复用工作区受控读取边界：对相对路径做归一化和工作区根 real-path 校验，仅允许 UTF-8 Markdown、无 NUL 字节且不超过固定上限。服务在同一短事务中保存快照元数据和 token digest；公开接口只返回标题、正文快照和安全渲染元数据，绝不返回物理路径或原始 token。

候选方案是公开读取时按 path 直接访问工作区；该方案会让磁盘后续修改影响已分享内容，并扩大路径穿越与工作区生命周期风险，拒绝采用。

### 3. Token 只在创建响应中明文出现

使用密码学随机 token 生成公开 URL，数据库保存 token 的 SHA-256 摘要用于匿名查询，同时保存使用服务端密钥加密的 token 密文，供已授权的共享列表再次生成可复制地址；数据库和日志均不保存 token 明文。加密密钥缺失时服务启动失败。管理 API 使用已登录身份和 session scope 授权；匿名读取只通过 token digest 查询有效、未过期记录。撤销采用软状态，保留审计和恢复判断，但公开读取立即失败。

### 4. Runtime tool 走平台内部发布边界

在 Nexum Runtime 注册 `publish_workspace_file_preview` resolver。resolver 接收相对 `filePath` 和可选标题，将当前 Runtime Session 标识与路径发送到平台内部发布端点；平台根据 Runtime Session 解析唯一的 quick/workspace scope，再执行工作区读取、快照保存和 URL 生成。Runtime 到平台的内部调用使用服务间凭据，不能由模型传入任意 scope、物理路径或 actor。

Tool 描述明确规定只有用户当前请求明确包含分享/公开/生成链接/发给他人意图时才可调用；普通写文件、预览、总结和任务完成不得调用。发布端点同时校验 Runtime Session 归属、当前活动会话状态、路径边界和幂等键。若当前部署尚未提供 Runtime 到平台的内部回调地址，启动配置必须 fail-fast，而不是静默禁用安全检查。

### 5. REST API 分离管理面和公开面

管理 API 按当前会话上下文提供分页查询和发布/撤销能力；公开 API 使用独立的匿名路径，仅返回公开快照。前端生成统一的共享 store adapter，将 quick session 和 workspace session 的 scope 映射到同一组件，不把完整会话对象作为组件 props 传递。

公开预览使用独立 `/share/articles/:token` 路由，不挂载登录后的 PlatformLayout；公开内容通过匿名 API 获取。Markdown 使用项目已有的渲染能力并增加危险 HTML、事件属性和危险 URL scheme 的清洗边界。

### 6. 右侧抽屉使用按打开触发的请求生命周期

两个会话页面复用 `SessionShareLinksDrawer`。按钮只负责打开抽屉；抽屉在 `open` 后开始当前 scope 的第一页查询，每次重新打开重新查询，不在页面初始化或切换会话时预取。列表保留分页内容，展示 loading、empty、error/retry 和 revoked 状态；请求序号或 scope guard 丢弃旧会话结果。复制是局部可恢复操作，撤销使用显式确认、pending 禁重入和成功后更新。

## Risks / Trade-offs

- [公开 token 被转发] → token 采用高熵随机值、只存摘要、支持撤销/过期；匿名读取增加限流和不暴露内部错误。
- [模型误调用发布 tool] → Tool 描述明确禁止自动发布，平台内部端点还校验当前 Runtime Session、活动状态和发布上下文；普通写文件路径不触发发布。
- [工作区路径越权] → 只接受相对路径，做 normalize、real-path 前缀和文件类型/大小检查；不信任模型传入的 workspace ID。
- [重复请求产生重复公开记录] → 使用 idempotency key 与 `(scope, path, contentHash, requestKey)` 唯一约束，事务内返回已确认结果。
- [大文章消耗数据库和公开响应] → 设置服务端快照上限、分页管理列表，公开读取使用有界正文；超限发布前拒绝。
- [Runtime 与平台回调配置错误] → 新增内部回调配置的环境分离、启动校验和 focused startup test；失败时返回可诊断稳定错误，不创建半记录。
- [Markdown XSS] → 公开页面只渲染清洗后的 Markdown，危险 HTML/URL 被转义或移除，并覆盖脚本注入测试。

## Migration Plan

1. 发布数据库迁移，添加共享记录表、唯一约束和有效 token 查询索引；旧数据无需回填。
2. 先部署后端管理/公开 API 与匿名页面，默认没有共享记录时不改变现有会话行为。
3. 部署 Runtime tool resolver 和内部回调配置；未配置时保持启动 fail-fast，避免出现未授权的半功能状态。
4. 部署前端抽屉和两个会话入口，确认抽屉未打开时没有共享列表请求。
5. 回滚时先停止 tool 暴露，再保留共享表和已生成链接的撤销能力；代码回滚不删除共享快照，避免已发地址出现不可解释的数据库缺失。

## Open Questions

- 公开地址的默认有效期由服务端常量定义，第一版不提供用户自定义期限；后续可在不改变 token 和读取契约的情况下增加配置或 UI 选项。
