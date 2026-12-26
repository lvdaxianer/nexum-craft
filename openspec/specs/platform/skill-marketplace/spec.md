# platform/skill-marketplace Specification

## Purpose

为平台管理员提供可持久化、可审核、可启停和可发布的逻辑 Skill 目录，并以不可变版本保证独立会话中的历史快照不受后续上传影响。

## Requirements

### Requirement: Skill resources are persisted with package metadata

系统 SHALL 持久化平台范围内的逻辑 Skill 与其不可变版本元数据，并将每个 Skill 包文件保存到受平台配置管理的文件存储中；上传请求只需要一个合法 ZIP 文件，系统 SHALL 从包名、包结构和 `SKILL.md` 描述生成名称与描述，并在列表响应返回稳定资源 ID、版本、标签、文件摘要、审核状态、启用状态和发布状态。一个 ZIP 可以包含多个顶层 Skill 目录，系统 SHALL 为每个合法目录创建独立 Skill 资源并以批量结果返回。多 Skill ZIP 根目录中的普通文件 SHALL 被忽略，不参与 Skill 解析、校验布局或拆出的 Skill ZIP 内容。

#### Scenario: Flat package derives name from ZIP filename

- **WHEN** 已认证且有权限的管理员上传 `code-review.zip`，且 ZIP 根目录直接包含 `SKILL.md`
- **THEN** 系统以 `code-review` 作为逻辑 Skill 名称，提取 `SKILL.md` 的 `description`，创建一个版本并以 `PENDING`、停用、下架状态返回

#### Scenario: Upload creates a pending resource

- **WHEN** 已认证且有权限的管理员上传合法 Skill ZIP
- **THEN** 系统创建一个待审核、停用、下架的逻辑 Skill 资源，并保存其当前版本

#### Scenario: Single-directory package derives name from the directory

- **WHEN** 管理员上传 `code-review.zip`，且 ZIP 中所有内容位于唯一顶层目录 `code-review/` 下并包含 `code-review/SKILL.md`
- **THEN** 系统以顶层目录名 `code-review` 作为逻辑 Skill 名称，提取 `SKILL.md` 的 `description`，创建一个待审核版本

#### Scenario: Multi-directory package creates independent Skills

- **WHEN** 管理员上传 `zz.zip`，且 ZIP 包含 `A/SKILL.md`、`B/SKILL.md` 和 `C/SKILL.md` 及各自目录内容
- **THEN** 系统创建名称分别为 `A`、`B`、`C` 的三个独立逻辑 Skill，每个 Skill 保存自己的独立 ZIP 内容、描述、摘要和待审核版本

#### Scenario: Multi-directory upload returns a batch result

- **WHEN** 合法 ZIP 包含一个或多个 Skill 目录
- **THEN** `POST /api/v1/skills` 成功响应的 `data.skills` 是创建资源列表，单目录上传也使用该列表结构

#### Scenario: Missing description does not block a valid package

- **WHEN** 合法 Skill 包的 `SKILL.md` 没有可解析的 `description` 字段
- **THEN** 系统将对应版本描述保存为空，仍按待审核、停用、下架状态创建版本，且新上传标签为空数组

#### Scenario: Invalid package layout is rejected without a resource

- **WHEN** ZIP 缺少合法的 `SKILL.md`，或包结构不满足扁平包/唯一顶层目录规则
- **THEN** 系统返回稳定校验错误且不创建逻辑 Skill 或版本

#### Scenario: Invalid package is rejected without a resource

- **WHEN** 上传内容不是合法 ZIP 或无法读取
- **THEN** 系统返回稳定校验错误且不创建逻辑 Skill、版本、文件对象或成功审计记录

#### Scenario: Root files are ignored for directory packages

- **WHEN** 多 Skill ZIP 包含 `A/SKILL.md`、`B/SKILL.md` 以及根目录的 `MANIFEST.md`、`README.md` 等普通文件
- **THEN** 系统忽略根目录普通文件，只按顶层 Skill 目录创建 `A`、`B`，且这些文件不会进入任一 Skill 的 ZIP 内容

#### Scenario: Invalid package layout is rejected without a resource

- **WHEN** ZIP 缺少合法的 `SKILL.md`，某个顶层 Skill 目录缺少直接的 `SKILL.md`，或存在无法归属到唯一顶层 Skill 目录的目录条目
- **THEN** 系统返回稳定校验错误且不留下可见逻辑 Skill、版本或半成品元数据

#### Scenario: One invalid Skill rejects the whole batch

- **WHEN** 多 Skill ZIP 中任一目录缺少 `SKILL.md`、名称不合法、同批次名称重复或违反包限制
- **THEN** 整个上传批次失败，不创建或暴露其中任何 Skill、版本、文件对象或成功审计记录

#### Scenario: Package limits and path safety remain enforced

- **WHEN** 上传文件超过大小、解压大小或条目数限制，或包含绝对路径、反斜杠路径、`.`、`..`、重复条目或非 ZIP 内容
- **THEN** 系统返回稳定校验错误且不写入可见逻辑 Skill、版本或文件对象

### Requirement: Skill listing is separated by review state

系统 SHALL 提供有界分页的逻辑 Skill 列表查询，并支持按待审核、已审核、启用状态和发布状态筛选；每个逻辑 Skill 在每个列表中最多出现一次，版本差异通过版本历史访问。

#### Scenario: Reviewed tab returns one card per logical Skill

- **WHEN** 一个逻辑 Skill 存在多个已审核版本且调用方查询已审核列表
- **THEN** 响应只返回一条该逻辑 Skill 记录，优先代表当前版本，且分页 `total` 按逻辑 Skill 数量计算

#### Scenario: Pending tab returns one latest pending record per logical Skill

- **WHEN** 一个逻辑 Skill 存在多个待审核版本且调用方查询待审核列表
- **THEN** 响应只返回一条该逻辑 Skill 记录，代表版本号最大的待审核版本，较早版本仍可从版本历史查询

#### Scenario: Pending update does not replace the reviewed card

- **WHEN** 一个逻辑 Skill 的当前版本已审核通过，同时存在新的待审核版本
- **THEN** 已审核列表仍展示当前版本，待审核列表单独展示该逻辑 Skill 的最新待审核版本，两个列表都不会产生重复卡片

#### Scenario: Pending tab only returns pending resources

- **WHEN** 调用方查询待审核列表
- **THEN** 响应不包含已通过或已驳回版本，并返回稳定分页信息和版本号

#### Scenario: Reviewed tab exposes rejection reason

- **WHEN** 调用方查询已审核列表且版本曾被驳回
- **THEN** 响应包含驳回状态、审核人、审核时间和安全的驳回原因

### Requirement: Review gates operational and publication state

系统 SHALL 要求 Skill 版本先完成审核，只有审核通过的当前版本才允许启用、发布或引用为 Runtime Global Skill；驳回版本 SHALL 保持不可用，且切换当前版本不得绕过审核。引用全局不要求发布为公共 Skill。

#### Scenario: Approving a resource enables later state changes

- **WHEN** 有审核权限的管理员审核通过待审核 Skill 版本
- **THEN** 版本变为已审核且保留停用、下架初始状态，并允许在被选为当前版本后执行后续状态操作

#### Scenario: Unreviewed resource cannot be enabled or published

- **WHEN** 调用方尝试启用或发布待审核、驳回的 Skill 版本
- **THEN** 系统返回稳定业务拒绝错误且当前 Skill 状态不变

#### Scenario: Disabling automatically takes a resource offline

- **WHEN** 管理员停用当前已启用的 Skill
- **THEN** 系统同时将其发布状态改为下架，且资源不再作为公共可用 Skill 返回

### Requirement: Global reference does not require publication

系统 SHALL 允许当前版本已审核通过且已启用但仍处于下架状态的 Skill 被引用到 Runtime Global Registry；发布状态只控制公共目录可见性。

#### Scenario: Offline enabled resource can be referenced globally

- **WHEN** 当前 Skill 已审核通过、已启用、未发布且管理员执行引用全局
- **THEN** 系统允许 Runtime 全局注册，不改变 Skill 的下架状态

### Requirement: Review and state changes are authorized, globally consistent, and auditable

系统 SHALL 对上传、版本审核、当前版本切换、启停、发布、下架、全局引用、取消全局和删除执行服务端权限校验，并为成功和业务拒绝的关键变更记录操作者、目标逻辑 Skill、目标版本、动作、结果和 trace ID；日志和响应不得包含文件内容、令牌或敏感凭据。

#### Scenario: Unauthorized state change is denied

- **WHEN** 已认证用户没有 Skill 管理或审核权限而调用任一 Skill 写接口
- **THEN** 系统返回 `403` 且不改变 Skill 资源、版本、Runtime 或全局引用状态

#### Scenario: Approved state change is auditable

- **WHEN** 管理员成功审核、切换当前版本、启用、停用、发布、下架、引用全局或取消全局 Skill
- **THEN** 系统保存包含操作者、逻辑 Skill ID、版本号、动作、结果和 trace ID 的审计记录

#### Scenario: Failed Runtime mutation is not persisted as successful

- **WHEN** Runtime 全局注册或注销失败
- **THEN** 平台不保存对应的成功状态，并返回可诊断但不泄露内部路径和响应正文的错误

### Requirement: Same-name upload follows enabled-state replacement rules

系统 SHALL 在同一平台内按去除首尾空格且不区分大小写的名称判定同一逻辑 Skill；公共 Skill 与个人 Skill 使用不同名称作用域。公共上传只与同平台未逻辑删除的公共资源匹配并创建递增版本，个人上传只与当前用户未逻辑删除的个人资源匹配并创建递增版本；同名公共 Skill SHALL 作为更高优先级来源，不得因当前用户存在同名个人 Skill 而拒绝公共上传。

#### Scenario: Public upload coexists with same-name personal Skill

- **WHEN** 当前用户已有名为 `code-review` 的个人 Skill，管理员上传同名公共 Skill ZIP
- **THEN** 系统创建独立的公共待审核资源，个人 Skill 保持不变，上传不返回状态冲突错误

#### Scenario: Public same-name upload replaces only the public resource

- **WHEN** 同平台已有名为 `code-review` 的公共 Skill，且当前用户也有同名个人 Skill，管理员再次上传公共 ZIP
- **THEN** 系统只为公共 Skill 创建下一个待审核版本，个人 Skill 及其版本不受影响

#### Scenario: Personal upload versions only the current user's personal resource

- **WHEN** 当前用户上传与自己已有个人 Skill 同名的新 ZIP
- **THEN** 系统为该个人资源创建下一个可用版本，不影响同名公共 Skill 或其他用户的个人 Skill

#### Scenario: Same-name resources remain isolated across users

- **WHEN** 两个用户分别上传同名个人 Skill
- **THEN** 两个个人资源可以共存，且每个用户的版本更新只作用于自己的资源

#### Scenario: Enabled same-name resource rejects replacement

- **WHEN** 管理员上传与已启用 Skill 规范化名称相同的新包
- **THEN** 系统创建新的待审核版本，原当前版本、原文件和启用/发布状态保持不变

#### Scenario: Disabled same-name resource is replaced

- **WHEN** 管理员上传与未启用 Skill 规范化名称相同的新包且上传校验成功
- **THEN** 系统保留逻辑 Skill 身份，创建下一个版本并将新版本置为 `PENDING`、停用、下架，历史版本仍可读取

#### Scenario: Replacement failure preserves the old resource

- **WHEN** 同名新版本在文件写入或元数据提交阶段失败
- **THEN** 系统返回失败结果，所有旧文件和旧版本状态仍可读取，失败文件不得成为可见版本

#### Scenario: Deleted same-name resource can be uploaded again

- **WHEN** 管理员上传与已逻辑删除 Skill 规范化名称相同的新包且上传校验成功
- **THEN** 系统创建新的未删除待审核逻辑 Skill，旧 Skill、旧版本、关联文件和场景模板引用保持可追踪，且两个资源主键不同

#### Scenario: Active same-name resources remain unique

- **WHEN** 管理员上传与同平台未逻辑删除 Skill 规范化名称相同的新包
- **THEN** 系统继续按对应作用域的同名替换规则处理活动资源，不允许公共资源或同一用户的个人资源产生两个同时未删除的同名逻辑 Skill

### Requirement: Review and state changes are authorized and auditable

系统 SHALL 对上传、版本审核、当前版本切换、启停、发布、下架和删除执行服务端权限校验，并为成功和业务拒绝的关键变更记录操作者、目标逻辑 Skill、目标版本、动作、结果和 trace ID；日志和响应不得包含文件内容、令牌或敏感凭据。

#### Scenario: Unauthorized state change is denied

- **WHEN** 已认证用户没有 Skill 管理或审核权限而调用写接口
- **THEN** 系统返回 `403` 且不改变 Skill 资源或版本

#### Scenario: Approved state change is auditable

- **WHEN** 管理员成功审核、切换当前版本、启用、停用、发布或下架 Skill
- **THEN** 系统保存包含操作者、逻辑 Skill ID、版本号、动作、结果和 trace ID 的审计记录

### Requirement: Deletion is explicit, recoverable, and cannot leave a global registration

系统 SHALL 只允许已停用且已下架的逻辑 Skill 被删除；删除必须经过明确确认对应的 API 调用，且已引用全局的 Skill 必须先成功取消 Runtime 引用。成功后逻辑 Skill 与其版本不再出现在列表中，同时保留审计记录、版本快照、关联文件和场景模板引用。

#### Scenario: Enabled or public resource cannot be deleted

- **WHEN** 调用方删除已启用、仍为公共状态或无法取消 Runtime 全局引用的 Skill
- **THEN** 系统返回业务拒绝错误且逻辑 Skill、版本和文件保持不变

#### Scenario: Disabled offline resource is deleted

- **WHEN** 管理员删除已停用且已下架的 Skill
- **THEN** 系统将逻辑 Skill 标记为已删除，从后续列表和可选项查询中排除该 Skill，同时保留版本记录、ZIP 文件和场景模板关联

#### Scenario: Delete failure does not hide a resource prematurely

- **WHEN** 已停用且已下架的 Skill 仍被场景模板引用，或逻辑删除的持久化事务失败
- **THEN** 成功删除时场景模板引用保持有效且不触发外键冲突；持久化失败时系统返回失败结果，逻辑 Skill、版本、文件和模板关联保持可追踪状态

### Requirement: Skill listing exposes global reference state

系统 SHALL 在 Skill 广场列表和状态变更响应中返回逻辑 Skill 当前是否已引用 Runtime Global，并保持该状态与成功的引用或取消操作一致。

#### Scenario: Reviewed card shows global state

- **WHEN** 管理员查询已审核 Skill 列表
- **THEN** 每个逻辑 Skill 摘要包含 `globalReferenced` 状态，前端可据此显示“引用全局”或“取消全局”

### Requirement: Ordinary users can read usable public Skill options

系统 SHALL 向已认证普通用户提供当前平台内已审核、已启用、已公开且未删除的 Skill 选项；普通用户 SHALL 不能通过该读取入口看到待审核、下架、停用或删除资源，Skill 管理写接口仍 SHALL 执行管理员权限校验。

#### Scenario: List usable Skills for project creation

- **WHEN** 普通用户打开项目创建页并读取 Skill 选项
- **THEN** 可用公共 Skill 正常返回，接口不返回无权限错误，隐藏不可用资源

#### Scenario: Ordinary user cannot publish a Skill

- **WHEN** 普通用户调用 Skill 审核、启用、发布、下线或删除接口
- **THEN** 服务端返回 `403` 且不改变资源、版本或发布状态

### Requirement: Marketplace supports a private personal upload mode

系统 SHALL 在 Skill 广场模块内提供个人上传模式；该模式复用广场的包校验和版本存储规则，但资源只归当前用户个人库使用，上传成功后直接可用且不要求人工审核。

#### Scenario: Personal upload does not enter the review queue
- **WHEN** 用户在 Skill 广场选择个人上传并提交合法 ZIP
- **THEN** 系统创建个人资源并直接返回可用状态，资源不出现在公共待审核队列

#### Scenario: Marketplace upload keeps its review gate
- **WHEN** 管理员使用现有 Skill 广场上传入口提交合法 ZIP
- **THEN** 系统继续创建待审核、停用、下架的广场资源，原审核流程不改变

### Requirement: Marketplace resources can be added to a personal library

系统 SHALL 允许已认证用户将可用的当前平台广场 Skill 加入或移出自己的个人库；该操作 SHALL 不修改广场 Skill 的审核、启用、发布或全局引用状态。

#### Scenario: Adding a marketplace Skill leaves marketplace state unchanged
- **WHEN** 用户把已审核、已启用、已公开的广场 Skill 加入个人库
- **THEN** 个人库新增绑定，广场资源状态保持不变

#### Scenario: Removing a marketplace Skill only removes the personal binding
- **WHEN** 用户从个人库移出一个广场 Skill
- **THEN** 系统删除该用户绑定，不删除广场资源、版本或其他用户绑定

### Requirement: Skill upload validation errors are actionable

系统 SHALL 保持 `SKILL_INVALID_RESOURCE` 的稳定错误码和 HTTP 状态；当 Skill 名称或 `SKILL.md` 描述违反服务端长度约束时，错误响应的 `message` SHALL 明确指出 Skill 名称、字段和允许长度，帮助用户修复 ZIP 后重试。

#### Scenario: Description exceeds the limit
- **WHEN** ZIP 中某个 Skill 的 `SKILL.md` description 超过 500 字符
- **THEN** 上传返回 `SKILL_INVALID_RESOURCE`，并在 message 中指出该 Skill、`description` 字段和 500 字符限制

#### Scenario: Existing valid upload contract remains stable
- **WHEN** ZIP 中所有 Skill 的结构和元数据均合法
- **THEN** 上传成功响应结构与现有公共/个人 Skill 上传接口保持不变
