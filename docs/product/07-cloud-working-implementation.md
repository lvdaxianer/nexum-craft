# 云端 Working 第一阶段实现契约

## 创建入口

创建项目使用 `POST /api/v1/projects/provision`。服务端要求平台根目录已配置且可写，同时校验文本模型和多模态模型必须存在、启用并匹配类型。

成功后一次性返回项目、首个工作区、首个 Nexum 会话和稳定会话路由。前端只有在 `status=READY` 且存在 `sessionRoute` 时才跳转；初始化失败会保留幂等键、检查点和错误码，同一请求重试不会重复创建项目和工作区。

## 物理目录

新资源统一落在：

```text
<platformRoot>/<projectId>/<workspaceId>/
├── references/
├── artifacts/
└── git/                 # 仅 Git 来源创建
```

浏览器不能提交任意物理路径。服务端只使用项目 ID 和工作区 ID 解析目录，并拒绝空根目录、非法标识和路径越界。

## 场景与会话

- `qa`：参考资料驱动的 AI 问答项目，首个工作区绑定一个长期主会话。
- `delivery`：代码交付项目，一个 Delivery Round 对应一个会话；需求分析、PRD、OpenSpec、开发、测试和部署阶段复用该会话。

平台通过 `NexumSessionGateway` 访问 Nexum-AI；Runtime 凭证和管理权限只存在于服务端。工作区会话恢复读取 `GET /api/v1/workspaces/{workspaceId}/session`，返回 `sessionId`、模型配置快照和 `lastEventSequence`，供断线续传和 Runtime 重启后的恢复流程使用。

前端 Chat Protocol 依赖锁定为 `nexum-ai@0.1.0-beta.4`。本项目不修改 Nexum-AI Runtime 内部实现，Runtime 协议适配由 Nexum-AI 侧维护。

## 当前边界

这一阶段完成创建、目录边界、首会话绑定、入口导航和失败重试契约；消息幂等、SSE 断线续传、事件心跳、取消/归档等运行时细节继续通过 `NexumSessionGateway` 的后续适配契约接入，不在浏览器直连 Runtime。
