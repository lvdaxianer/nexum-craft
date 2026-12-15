# 弹框数据加载

## Purpose

为平台业务详情 Dialog、Drawer 和嵌套详情层定义统一的数据读取时机，确保未打开的详情层不产生额外请求，打开后按稳定资源 ID 加载并可安全重试。

## Requirements

### Requirement: Business detail overlays load data on open

系统 SHALL 仅在用户打开业务详情 Dialog、Drawer 或嵌套详情层后读取该层专属数据；页面列表请求不得代替或提前触发详情层请求。

#### Scenario: Closed project overlay does not load project resources

- **WHEN** 用户仅进入项目列表页但未打开任一项目弹框
- **THEN** 系统不得为项目弹框发起按项目 ID 的详情或工作区请求

#### Scenario: Opening a project overlay loads scoped data

- **WHEN** 用户点击打开指定项目的项目弹框
- **THEN** 系统按项目 ID 请求项目详情，并按项目 ID 请求该项目的工作区列表

#### Scenario: Opening a workspace overlay loads current data

- **WHEN** 用户点击打开指定工作区详情弹框
- **THEN** 系统按工作区 ID 请求工作区详情，并在详情层挂载后按工作区 ID 请求快照数据

### Requirement: Existing overlay data remains local when no detail read is needed

系统 SHALL 对纯表单、确认操作或列表响应已包含完整展示字段的弹框保持无额外打开读取请求；尚未实现真实后端能力的弹框 SHALL 使用现有 mock 数据或明确空状态。

#### Scenario: Confirm-only overlays do not read on open

- **WHEN** 用户打开删除、停用、撤销或取消等确认弹层但尚未确认
- **THEN** 系统不得发送业务读取请求，只有用户确认后才发送对应变更请求

#### Scenario: Version history keeps open-triggered loading

- **WHEN** 用户打开 Skill 版本历史抽屉
- **THEN** 系统按 Skill ID 请求版本列表；关闭抽屉或未打开抽屉不得触发该请求

#### Scenario: Unimplemented details use mock or empty state

- **WHEN** 弹框展示的业务能力尚未提供真实详情接口
- **THEN** 系统继续使用已有 mock 数据，或展示明确的未上线/空状态，不伪造真实接口成功结果

### Requirement: Overlay loading is recoverable and isolated

系统 SHALL 为打开后触发的详情请求提供局部加载、错误提示和重试，并按稳定资源 ID 隔离状态，避免切换或关闭弹框时旧响应覆盖新资源。

#### Scenario: Overlay request failure can be retried

- **WHEN** 详情请求失败
- **THEN** 弹框保留可关闭的错误状态和重试操作，重试成功后只更新当前资源内容

#### Scenario: Switching overlay targets ignores stale responses

- **WHEN** 用户快速关闭一个资源弹框并打开另一个资源弹框，且前一个请求晚于后一个请求返回
- **THEN** 前一个响应不得覆盖后一个资源的详情、工作区或快照内容

### Requirement: Workspace version management opens in a right-side drawer

系统 SHALL 将工作区同步状态面板中的版本管理入口呈现为右侧版本抽屉，并在当前页面或父级抽屉上方展示版本时间线；该入口不得默认导航离开当前上下文。

#### Scenario: Open versions from the session resource drawer

- **WHEN** 用户在会话页的工作区资源抽屉中点击“版本管理”
- **THEN** 系统在当前资源抽屉上方打开工作区版本抽屉，当前会话页面保持不变

#### Scenario: Open versions from the workspace detail drawer

- **WHEN** 用户在工作区详情抽屉中点击“版本管理”
- **THEN** 系统在工作区详情抽屉上方打开工作区版本抽屉，工作区详情抽屉保持打开

### Requirement: Closing the workspace version drawer restores its parent context

系统 SHALL 支持通过关闭按钮、Escape 或遮罩关闭工作区版本抽屉；关闭后 SHALL 恢复打开版本抽屉前的页面与父级抽屉状态，不得跳转到工作区版本完整页面。

#### Scenario: Close versions and return to the resource drawer

- **WHEN** 用户关闭从会话资源抽屉打开的工作区版本抽屉
- **THEN** 版本抽屉消失，工作区资源抽屉仍然可见且其状态保持不变

#### Scenario: Close versions and return to the workspace detail drawer

- **WHEN** 用户关闭从工作区详情抽屉打开的工作区版本抽屉
- **THEN** 版本抽屉消失，工作区详情抽屉仍然可见且其状态保持不变

### Requirement: Workspace version drawer loads scoped data on open

系统 SHALL 仅在工作区版本抽屉打开后按工作区 ID 加载版本时间线，并在请求失败时保留可关闭的错误状态与重试入口；关闭抽屉不得触发额外的版本列表请求。

#### Scenario: Load the current workspace versions

- **WHEN** 版本抽屉以工作区 ID 打开
- **THEN** 系统加载该工作区的版本时间线，并展示局部加载状态或已加载的版本内容

#### Scenario: Retry a failed version load

- **WHEN** 版本列表加载失败且用户点击重试
- **THEN** 系统仅重试当前工作区的版本请求，成功后更新当前版本抽屉内容

#### Scenario: Preserve direct version page access

- **WHEN** 用户直接访问 `/workspaces/:id/versions`
- **THEN** 系统仍展示完整工作区版本页面，不要求先打开右侧版本抽屉
