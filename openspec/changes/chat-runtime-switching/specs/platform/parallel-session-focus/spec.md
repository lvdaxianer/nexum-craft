# Spec Delta

## MODIFIED Requirements

### Requirement: 小卡片点击直达完整会话页与旧链接兼容

点击小卡片任一会话行 SHALL 直接通过前端路由跳转到平台已有的完整会话页：项目工作区会话跳转到 `/workspaces/{workspaceId}/session`，独立快速会话跳转到 `/sessions?session={conversationSessionId}`，跳转后 SHALL 不挂载任何右侧会话抽屉、不生成 `focusSession` 查询参数，并 SHALL 复用布局层已有聊天运行时而不创建第二份前台聊天 SSE。若当前完整页面已经展示同一会话目标，点击该行时 SHALL 保持在原页面并聚焦原聊天区域而不重复 push 或挂载第二份聊天实例。对于历史遗留地址栏中的 `focusSession` 参数，系统 SHALL 在路由进入时一次性重定向（`router.replace`）到对应的完整会话地址并移除该参数（非法值仅剔除该参数），不打开任何抽屉。

#### Scenario: 点击项目会话行跳转工作区会话页
- **WHEN** 用户在小卡片点击一个项目工作区会话行
- **THEN** 主页面路由跳转到 `/workspaces/{workspaceId}/session`，页面不渲染右侧抽屉元素、地址栏不含 `focusSession` 参数，并复用已有聊天运行时

#### Scenario: 点击快速会话行跳转独立会话页
- **WHEN** 用户在小卡片点击一个独立快速会话行
- **THEN** 主页面路由跳转到 `/sessions?session={conversationSessionId}` 并展示对应会话，页面不渲染右侧抽屉元素且不创建第二个聊天 SSE

#### Scenario: 点击当前页已展示会话不重复导航或挂载抽屉
- **WHEN** 用户已在 `/sessions?session=X` 页面且点击小卡片中同一个会话行
- **THEN** 地址栏保持当前完整会话路由不新增重复历史项，系统聚焦原聊天且不出现抽屉 DOM 或第二个聊天实例

#### Scenario: 旧 focusSession 链接自动重定向到完整会话地址
- **WHEN** 用户打开带有 `?focusSession=quick:<id>` 或 `?focusSession=workspace:<id>` 的历史链接
- **THEN** 系统通过 `router.replace` 将地址替换为 `/sessions?session=<id>` 或 `/workspaces/<id>/session` 并移除 `focusSession` 参数，不渲染抽屉
