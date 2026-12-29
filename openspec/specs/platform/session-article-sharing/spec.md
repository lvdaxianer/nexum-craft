# platform/session-article-sharing Specification

## Purpose
为快速会话和项目工作区会话提供由用户明确触发的 Markdown 文章公开分享能力，使 Agent 生成的工作区文件可以形成可撤销、可查询、可复制的在线预览地址，同时不因普通文件操作意外公开内容。

## Requirements

### Requirement: Shared records are scoped to an authorized session

系统 SHALL 将共享记录绑定到快速会话或项目工作区会话，并且只有当前用户有权访问该会话时才能创建、查询或撤销其共享记录；列表 SHALL 返回稳定分页元数据。

#### Scenario: Authorized quick session lists shares
- **WHEN** 用户打开自己快速会话的共享地址抽屉
- **THEN** 系统返回该快速会话的共享记录分页，不返回其他会话的记录

#### Scenario: Authorized project session lists shares
- **WHEN** 用户打开自己项目工作区会话的共享地址抽屉
- **THEN** 系统返回该工作区会话绑定的共享记录分页，不返回其他项目或工作区的记录

#### Scenario: Foreign session access is rejected
- **WHEN** 用户使用不属于自己的会话标识查询、创建或撤销共享记录
- **THEN** 系统返回稳定的未找到或无权限错误，且不泄露共享记录内容

### Requirement: Publishing requires explicit user sharing intent

系统 SHALL 只在当前用户明确要求分享、公开、生成链接或发送给他人时允许 Agent 发布工作区文件；普通写文件、预览、总结或完成任务 SHALL NOT 创建共享记录。

#### Scenario: Explicit share request publishes a file
- **WHEN** 用户明确要求 Agent 分享当前文章，且 Agent 使用当前会话的发布能力提交有效文件路径
- **THEN** 系统创建共享快照并向 Agent 返回真实可访问的公开预览地址

#### Scenario: Ordinary file creation does not publish
- **WHEN** Agent 仅按用户要求创建或修改 Markdown 文件而用户未要求分享
- **THEN** 系统不创建共享记录、不生成公开 token

### Requirement: Publishing reads only a safe workspace-relative Markdown file

发布 SHALL 只接受当前会话工作区根目录下的规范化相对文件路径和有界文件大小；系统 SHALL 拒绝绝对路径、路径穿越、越过工作区根的链接路径、目录、不可读文件和超限内容。Tool SHALL 明确告知 Agent 路径基准和有效示例。

#### Scenario: Valid workspace file is snapshotted
- **WHEN** 发布工具提交当前会话工作区根目录下的 `artifacts/a.md`、`notes/readme.txt`、`reports/budget.xlsx` 或 `docs/manual.pdf`，且文件满足大小限制
- **THEN** 系统保存发布时的不可变内容快照、路径、文件名、类型、大小和预览模式，并返回共享地址

#### Scenario: Path traversal is rejected
- **WHEN** 发布工具提交包含 `../`、绝对前缀、会话 ID 前缀或规范化后位于工作区外的路径
- **THEN** 系统返回稳定的路径校验错误，不读取文件、不创建记录

#### Scenario: Directory is rejected as a file
- **WHEN** 发布工具提交 `artifacts` 或其他目录路径
- **THEN** 系统返回稳定的内容校验错误，不创建共享记录

#### Scenario: Session workspace root is unavailable
- **WHEN** 当前会话已绑定的工作区根目录不存在、不可读，且无法按受控会话目录规则恢复未持久化的旧路径
- **THEN** 系统返回独立的工作区不可用错误，而不是把问题伪装成用户文件路径错误

#### Scenario: Legacy pending workspace is recoverable
- **WHEN** 旧会话记录仍保存 `_pending/...`，但按平台受控规则生成的 `_sessions/<workspaceId>` 目录真实存在
- **THEN** 系统使用该受控目录读取文件，不接受任意数据库路径或模型提供的物理路径

#### Scenario: Unsupported or oversized file is rejected
- **WHEN** 发布工具提交不可读文件、越过工作区边界的软链接或超过服务端上限的文件
- **THEN** 系统返回稳定的内容校验错误，不创建部分共享记录

### Requirement: Publication is idempotent and snapshot-based

同一会话、同一路径和同一文件内容摘要的重复发布请求 SHALL 可安全重试并返回同一有效共享结果；文件内容变化后，即使路径和幂等键相同，也 SHALL 不复用内容已变化前的旧快照。

#### Scenario: Retried publish reuses the result
- **WHEN** 同一发布请求因网络重试再次到达且请求幂等标识相同
- **THEN** 系统返回原共享记录和公开地址，不创建第二条等价记录

#### Scenario: File changes after publishing
- **WHEN** 工作区文件在发布后被修改
- **THEN** 已有公开地址仍展示原发布快照，只有新的显式分享请求才创建或更新新的快照

#### Scenario: Same-content retry reuses the result
- **WHEN** 同一发布请求因网络重试再次到达且请求幂等标识、路径和文件内容摘要均相同
- **THEN** 系统返回原共享记录和公开地址，不创建第二条等价记录

#### Scenario: Changed content creates a new snapshot
- **WHEN** 同一会话中的同一路径在首次发布后被修改，并再次发起明确分享请求
- **THEN** 系统创建并返回包含新正文快照的新共享记录，不返回旧正文地址作为本次结果

### Requirement: Public preview links are anonymous, revocable, and time-bounded
公开地址 SHALL 使用不可猜测的 bearer token 读取已发布快照，无需登录；共享记录被撤销或过期后 SHALL 立即停止公开读取。公开读取 SHALL 只返回安全的文件元数据和预览所需内容，下载接口 SHALL 返回正确的媒体类型和附件文件名，不得返回工作区物理路径、token 摘要或内部异常。

#### Scenario: Anonymous visitor opens an active link
- **WHEN** 未登录访问者使用有效且未过期的公开地址
- **THEN** 系统返回文件标题、文件名、媒体类型、大小、预览模式、过期时间和文本预览内容或下载地址

#### Scenario: Anonymous visitor downloads an active file
- **WHEN** 未登录访问者访问有效共享地址的下载入口
- **THEN** 系统返回发布时保存的原始文件字节、正确的 `Content-Type` 和安全的 `Content-Disposition` 文件名

#### Scenario: Revoked link cannot be opened
- **WHEN** 共享创建者成功撤销公开地址后再次访问该地址
- **THEN** 系统返回稳定的不可用结果，不返回文章正文

#### Scenario: Expired link cannot be opened
- **WHEN** 公开地址超过有效期
- **THEN** 系统返回稳定的不可用结果，并不重新激活或延长共享记录

#### Scenario: Revoked or expired link cannot be opened or downloaded
- **WHEN** 共享创建者撤销公开地址，或公开地址超过有效期后访问预览或下载入口
- **THEN** 系统返回稳定的不可用结果，不返回文件内容

### Requirement: Session pages expose lazy shared-address management

快速会话和项目工作区会话 SHALL 在顶部提供共享地址入口；共享列表 SHALL 只在用户打开右侧抽屉后查询，抽屉关闭或页面初始化时不得提前查询，每次重新打开 SHALL 获取当前会话的最新分页数据。

#### Scenario: Closed drawer does not load shares
- **WHEN** 用户进入会话页面但没有打开共享地址抽屉
- **THEN** 前端不发起共享列表请求

#### Scenario: Opening drawer loads current shares
- **WHEN** 用户点击共享地址入口并打开右侧抽屉
- **THEN** 前端发起当前会话的分页查询并展示局部加载状态，成功后展示列表或空状态

#### Scenario: Drawer request fails recoverably
- **WHEN** 共享列表请求失败或超时
- **THEN** 抽屉保留可见上下文，停止加载并显示可理解错误和重试入口，不重复发起未触发的请求

### Requirement: Shared address actions provide reliable feedback

共享列表 SHALL 支持打开公开预览和复制地址；复制或撤销操作 SHALL 有进行中/成功/失败反馈，禁止重复触发，失败时保留地址和重试上下文，只有服务端确认撤销成功后才从列表更新状态。

#### Scenario: User copies a shared address
- **WHEN** 用户在共享抽屉点击复制
- **THEN** 系统复制真实公开地址并显示可感知的成功反馈；Clipboard 不可用时提供可选中的地址文本

#### Scenario: User revokes a shared address
- **WHEN** 用户确认撤销某条共享记录
- **THEN** 请求期间按钮保持忙碌并禁止重复提交，服务端成功后记录变为已撤销或从有效列表中移除

#### Scenario: Revoke fails
- **WHEN** 撤销请求失败
- **THEN** 抽屉保留该记录和错误信息，恢复可操作状态并提供重试，不显示虚假的撤销成功

### Requirement: Markdown preview is safely rendered
公开预览 SHALL 按文件预览模式安全渲染 Markdown、纯文本、PDF、DOCX、XLSX 和图片；其他文件 SHALL 显示安全的文件名、类型和大小，并提供下载。任何预览和下载都不得执行脚本、事件属性或危险协议。

#### Scenario: Markdown and text files are readable
- **WHEN** 访问有效共享地址且快照为 Markdown、TXT、properties、JSON、YAML、XML、代码或日志文本
- **THEN** 公开页面显示安全的文本内容，Markdown 保留文章结构，纯文本按等宽或保留换行方式展示，并提供下载

#### Scenario: Markdown article is readable
- **WHEN** 访问有效共享地址且快照包含 Markdown 标题、代码块和表格
- **THEN** 公开页面以文章布局展示这些结构，不要求访问平台后台

#### Scenario: Unsafe Markdown is neutralized
- **WHEN** 快照包含脚本、事件处理属性或 `javascript:` 等危险链接
- **THEN** 页面不执行脚本、不触发危险协议，并保留安全的可读文本或安全链接表现

#### Scenario: PDF, Word and workbook files are previewable
- **WHEN** 访问有效共享地址且快照为 PDF、DOCX 或 XLSX
- **THEN** 公开页面使用对应的安全预览器展示文件内容，并提供下载入口；预览失败时仍显示可理解的错误和下载入口

#### Scenario: Image files are previewable
- **WHEN** 访问有效共享地址且快照为受支持的图片类型
- **THEN** 公开页面显示图片预览、文件名和下载入口，不执行图片携带的脚本内容

#### Scenario: Other binary files fall back to download
- **WHEN** 访问有效共享地址且快照类型无法安全在线预览
- **THEN** 公开页面显示文件名、媒体类型和大小，并提供下载入口，不把二进制字节当文本渲染

### Requirement: Shared address actions preserve context while refreshing

共享地址抽屉在已有记录刷新或翻页期间 SHALL 保留当前列表和行标识，仅显示局部进行中状态；失败时 SHALL 保留当前列表并提供重试入口。

#### Scenario: Existing rows remain visible during refresh
- **WHEN** 用户在已加载共享列表后触发刷新或翻页，且请求尚未完成
- **THEN** 已有共享记录行继续显示，刷新状态不替换整个列表

### Requirement: Shared records provide direct preview access

共享抽屉 SHALL 为有效共享记录提供直接打开在线预览的安全链接；已撤销或已过期记录 SHALL 不提供可用预览入口。

#### Scenario: User opens an active preview
- **WHEN** 用户点击有效共享记录的预览操作
- **THEN** 系统在新标签页打开该记录的真实公开预览地址，并使用安全的外部窗口隔离属性

### Requirement: Publish tool exposes an explicit path contract

发布 Tool 的参数描述 SHALL 说明 `filePath` 是当前会话工作区根目录下的相对文件路径，并给出正确和错误示例；Tool 不得把工作区物理路径、会话 ID 前缀或目录路径当作有效文件路径。

#### Scenario: Agent receives the canonical path guidance
- **WHEN** 模型读取发布 Tool 定义
- **THEN** 定义明确说明 `artifacts/a.md` 是有效写法，`/absolute/path/a.md`、`_sessions/<sessionId>/artifacts/a.md` 和 `artifacts/` 不是有效写法

#### Scenario: Tool submits only the canonical relative path
- **WHEN** 模型按 Tool 契约提交 `artifacts/a.md`
- **THEN** Runtime 向平台提交同一个工作区相对路径，不把 Runtime 进程当前目录或物理工作区路径拼入参数
