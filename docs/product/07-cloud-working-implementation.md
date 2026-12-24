# 云端 Working 第一阶段实现契约

## 创建入口

创建项目使用 `POST /api/v1/projects/provision`。服务端要求平台根目录已配置且可写，同时校验文本模型和多模态模型必须存在、启用并匹配类型。

成功后一次性返回项目、首个工作区、首个 Nexum 会话和稳定会话路由。前端只有在 `status=READY` 且存在 `sessionRoute` 时才跳转；初始化失败会保留幂等键、检查点和错误码，同一请求重试不会重复创建项目和工作区。

平台设置使用真实的 `GET/PUT /api/v1/platform/settings` 接口。保存根目录时，服务端会先校验并准备目录：空路径返回 `ROOT_INVALID`，不存在的目录会被创建，路径是文件、无法创建或不可写时返回 `ROOT_UNAVAILABLE`。根目录及 `_platform/{tmp,trash,locks}` 准备成功后才持久化设置并更新运行时配置；服务重启后恢复最后一次成功保存的根目录。

## 物理目录

新资源统一落在：

```text
<platformRoot>/<projectId>/<workspaceId>/
├── references/{raw,prd,openspec,design,api,assets}/
├── artifacts/
└── git/                 # 仅 Git 来源创建
```

浏览器不能提交任意物理路径。服务端只使用项目 ID 和工作区 ID 解析目录，并拒绝空根目录、非法标识和路径越界。

## 场景与会话

- `qa`：参考资料驱动的 AI 问答项目，首个工作区绑定一个长期主会话。
- `delivery`：代码交付项目，一个 Delivery Round 对应一个会话；需求分析、PRD、OpenSpec、开发、测试和部署阶段复用该会话。

平台通过 `NexumSessionGateway` 访问 Nexum-AI；Runtime 凭证和管理权限只存在于服务端。工作区会话恢复读取 `GET /api/v1/workspaces/{workspaceId}/session`，返回 `sessionId`、模型配置快照和 `lastEventSequence`，供断线续传和 Runtime 重启后的恢复流程使用。

平台侧生命周期入口包括 `GET /api/v1/projects/{projectId}/provisioning`（恢复初始化检查点）、`GET /api/v1/workspaces/{workspaceId}/session`（幂等找回或创建绑定）和 `POST /api/v1/workspaces/{workspaceId}/session/archive`（归档绑定）。

项目创建仍然保留独立的根目录状态检查和后端二次校验，不能仅依赖浏览器按钮禁用状态。

真实 API 模式下，浏览器只访问同源的 `/api/v1/workspaces/{workspaceId}/session/nexum/**` 代理。平台后端校验当前工作区绑定的 session ID、转发 `Last-Event-ID`/`afterSequence`，透传 Runtime 的 SSE 心跳与事件，并单调保存已观察到的事件序号；归档会话会被代理拒绝。消息幂等键、消息/事件/执行持久化、取消、失败和重试由 `nexum-ai@1.1.2` Runtime 的协议与持久化层提供，平台保留业务绑定、模型快照、恢复游标和归档状态。

前端 Chat Protocol 依赖锁定为 `nexum-ai@1.1.2`。本项目不修改 Nexum-AI Runtime 内部实现，Runtime 协议适配由 Nexum-AI 侧维护。

## 当前边界

平台负责项目、工作区、Delivery Round 和会话绑定的业务生命周期；Nexum-AI 1.0.1 负责会话内消息、事件、执行状态和 Runtime 恢复。平台不实现多人同时编辑同一文件，也不把 Runtime 管理 API 或 token 暴露给浏览器。
