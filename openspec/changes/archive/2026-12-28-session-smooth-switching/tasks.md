# Tasks

## 1. 跨路由挂载与搬移保护

- [x] 1.1 新增 `<nexum-chat>` 移动保护模块及单元测试（同任务搬移不销毁重建，真实离开文档后清理），并改造 `SessionRuntimeHost` 使用 DOM 元素引用作为 Teleport 目标、补充同名槽位替换回归测试。

## 2. 快速切换无闪烁

- [x] 2.1 `SessionChatPane` 延迟加载遮罩并为缓存命中切换补充不闪遮罩测试；`SessionWorkbenchPage` HTTP 分支保持槽位稳定、遮罩与 `inert` 隔离旧聊天且新绑定后原子激活。
- [x] 2.2 运行 focused/full 单测、类型检查、生产构建及真实浏览器跨页后退与快速切换验证，完成代码审查并归档。
