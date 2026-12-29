# Spec Delta

## MODIFIED Requirements

### Requirement: Workspace rename is reflected across workspace surfaces

系统 SHALL 在重命名成功后将最新名称同步到工作区列表、工作区标签和当前会话的标题展示；当请求失败、超时或因服务不可达而无法建立连接时，系统 SHALL 停止提交中的 loading，保留用户输入，显示可理解的错误，并允许用户重试；不得让重命名界面无限停留在提交中状态。云端会话页的工作区标签 SHALL 提供右键重命名入口。

#### Scenario: Open rename from a project session tab

- **WHEN** 用户在云端会话页右击任意可访问的工作区标签
- **THEN** 系统阻止该标签区域的浏览器默认菜单，显示包含“重命名”的工作区菜单，并以被右击的工作区为目标

#### Scenario: Update all visible workspace labels after rename

- **WHEN** 重命名接口成功返回新的工作区名称
- **THEN** 所有引用该工作区 ID 的已加载展示区域更新名称，其他工作区和用户输入保持不变

#### Scenario: Preserve input after a failed rename

- **WHEN** 重命名请求失败
- **THEN** 重命名界面停止加载、保留用户输入并显示可理解的错误和重试入口

#### Scenario: Stop loading after an unreachable API

- **WHEN** 用户提交合法工作区名称，但真实 API 因服务停止或网络不可达而失败
- **THEN** 重命名弹窗停止 loading、保留输入并显示中文错误，用户可以再次点击保存

#### Scenario: Stop loading after a request timeout

- **WHEN** 用户提交合法工作区名称且真实 API 在默认请求 deadline 内没有返回
- **THEN** 客户端中止该请求，重命名弹窗停止 loading、保留输入并显示超时错误，用户可以再次点击保存

#### Scenario: Preserve existing success and server-error behavior

- **WHEN** 重命名 API 成功或返回服务端业务错误
- **THEN** 成功时仍只在确认成功后关闭弹窗并同步名称，业务错误时仍保留输入并显示服务端错误，不改变原有接口契约
