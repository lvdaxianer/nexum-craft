# Proposal

## Why

当前平台创建 Nexum Session 时没有强制开启 Goal Mode，导致新会话可能继续使用默认权限交互行为。与此同时，项目只保存 Git 地址和分支，没有按当前用户管理 SSH/HTTPS 凭据，私有仓库无法在初始化阶段稳定 Clone。

现在需要把会话能力和代码来源凭据纳入平台受控边界：所有新会话默认进入 Goal Mode，每个用户可以维护自己的 Git 地址凭据，项目初始化时按 Git 地址前缀自动匹配并安全准备代码。

## What Changes

- 强制所有平台 Runtime Session 创建请求携带 `goalMode: true`，不允许客户端关闭。
- 新增用户级 Git 凭据管理，支持 SSH 私钥/Passphrase 和 HTTPS 用户名/Token。
- 按 `platformId + userId` 隔离凭据，凭据密文保存，API 不返回敏感明文。
- 支持按 Git 地址前缀自动匹配凭据，使用最长前缀优先并拒绝同级冲突。
- 项目初始化时由平台安全执行 Git Clone，按仓库独立记录准备状态并支持失败重试。
- 在右上角头像菜单增加“账号能力 → Git 凭据”入口，供所有登录用户管理自己的凭据。

## Capabilities

### New Capabilities

- `identity/git-credentials`: 用户级 Git 凭据的保存、隔离、地址匹配和安全使用。

### Modified Capabilities

- `platform/nexum-runtime-bridge`: 新建 Runtime Session 必须开启 Goal Mode。
- `platform/project-multi-repository`: 项目仓库初始化使用当前用户凭据并保持逐仓库可观察、可重试。
- `platform/session-source-preparation`: Git 来源准备从仅由 Agent 执行扩展为平台安全准备，并保留来源边界和失败恢复语义。

## Impact

- 后端：新增 Git 凭据领域、加密存储、用户隔离 API、地址匹配服务和 Git 来源准备服务；修改 Runtime Gateway、Delivery Bridge、项目初始化和仓库状态持久化。
- 前端：修改头像菜单和路由，新增个人 Git 凭据列表及表单页面，补充中英文文案和交互测试。
- 数据库：新增用户 Git 凭据表，并为仓库准备状态增加持久化字段或关联表。
- 安全边界：私钥、Passphrase、Token 不得进入 URL、命令行参数、Prompt、日志或 API 响应；SSH 主机校验不得通过关闭校验绕过。
- 接口文档：新增 Git 凭据模块 API 文档，并更新受影响的项目初始化接口说明。
