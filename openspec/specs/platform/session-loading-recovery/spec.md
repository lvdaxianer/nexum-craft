# platform/session-loading-recovery Specification

## Purpose
为会话页面提供可诊断、可恢复的加载边界，使网络抖动、认证刷新失败或旧请求竞态不会永久锁定整页交互。

## Requirements

### Requirement: Blocking loading has a bounded recovery path

全屏阻塞加载 SHALL 只在明确的阻塞操作进行期间展示；操作成功、失败、超时或认证失效后 SHALL 释放遮罩并恢复页面可操作性。

#### Scenario: Protected request times out
- **WHEN** 会话相关的受保护请求超过其等待期限
- **THEN** 页面停止全屏遮罩，保留会话选择和标题，并显示可重试的错误状态

#### Scenario: Authentication refresh fails
- **WHEN** 受保护请求收到 401 且 Refresh Cookie 无法恢复
- **THEN** 全屏遮罩被释放，应用清理失效登录态并进入登录恢复路径，不继续锁定原页面

### Requirement: Background session activity does not block page interaction

后台轮询、事件重连和非阻塞会话状态同步 MUST NOT 触发覆盖整页且锁定点击的 Loading；它们 SHALL 使用局部状态或静默恢复反馈。

#### Scenario: Session event stream reconnects
- **WHEN** 会话事件流暂时断开并自动重连
- **THEN** 已显示的会话列表和聊天历史保持可操作，页面不出现全屏锁定遮罩

### Requirement: Loading failures remain diagnosable

加载状态 SHALL 能关联到正在等待的操作来源；出现长时间等待时，诊断信息 SHALL 能区分会话元数据、认证刷新和后台轮询，而不暴露凭据。

#### Scenario: A page remains in a loading state
- **WHEN** 用户看到加载遮罩超过正常请求等待期限
- **THEN** 开发诊断可定位未完成操作来源，且用户界面提供明确的失败或重试路径
