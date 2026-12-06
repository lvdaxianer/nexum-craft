# 云端会话权限认证修复设计

## 问题

已登录用户进入云端会话时，权限设置请求返回 `401 未认证`。原因是 Nexum adapter 的权限策略辅助方法绕过了应用传入的认证 `fetch`，直接使用浏览器全局 `fetch`。此外，工作区 Chat Surface 在业务 adapter 准备完成前挂载，会短暂请求默认 `127.0.0.1:4097`。

## 方案

在前端建立统一的认证 Nexum adapter 边界：普通协议请求和权限策略请求都使用带 Access Token 的 fetch；Session 和 Delivery 复用同一 helper，仅保留各自的 bridge URL 与消息幂等键差异。聊天组件通过 DOM property 在连接前拿到 adapter，并在 adapter 准备完成后再挂载。

## 验收

- 权限策略 GET、DELETE、POST 请求携带当前 Access Token。
- 权限设置可以读取并切换模式，不再显示“未认证”。
- 工作区会话初始化不再请求 `127.0.0.1:4097`。
- 前端 focused test、完整 unit、typecheck、build 和真实浏览器联调全部通过。
