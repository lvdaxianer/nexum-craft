# Proposal

## Why

快速会话同页切换已保留挂载槽，但跨路由切换（快速会话与工作区会话互切、浏览器后退/前进）仍会留下空白聊天区：Teleport 使用选择器字符串作为目标，路由替换同名槽位 DOM 后不会迁移宿主，宿主被遗留在已分离的旧槽位中。同时，跨容器移动会触发 `<nexum-chat>` 断开/重连并完整重建 Solid 应用，首次加载还会出现重复的 state/history 请求；快速同页切换与工作区切换也会因立即显示遮罩或拆掉旧槽位而闪烁。

## What Changes

- 运行时宿主以真实 DOM 元素引用作为 Teleport 目标，槽位元素实例变化时可靠迁移，不再依赖同名字符串选择器变化。
- 为 `<nexum-chat>` 增加可幂等安装的移动保护：同一任务内断开并重新连接的瞬时搬移不销毁聊天实例，真正离开文档后再执行原始清理。
- 快速会话元数据切换的加载遮罩延迟显示，缓存命中的短等待不闪遮罩。
- 工作区 HTTP 会话切换保持挂载槽稳定，切换加载期间用局部遮罩与 `inert` 隔离旧聊天交互，新绑定就绪后原子替换目标；外部页面遗留目标仍在加载前清理。

## Capabilities

### New Capabilities

<!-- None. -->

### Modified Capabilities

- `platform/session-runtime-switching`: 跨路由槽位替换与快速连续切换时保持单一前台聊天实例可恢复、无空白、无多余重建闪烁。

## Impact

仅影响前端 `SessionRuntimeHost`、`AgentChatSurface`、会话生命周期保护模块、`SessionChatPane`、`SessionWorkbenchPage` 及相关测试与规格；不改后端接口或 Runtime 任务语义。
