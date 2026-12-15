# Spec Delta

## ADDED Requirements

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
