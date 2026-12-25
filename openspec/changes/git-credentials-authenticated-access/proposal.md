# Proposal

## Why

Git 凭据是登录用户的个人账号能力，不应依赖平台设置、治理菜单或组织管理权限。当前接口没有注册为“仅认证”策略，普通已登录用户会被统一授权管理器拒绝，导致用户无法维护自己的凭据，也无法在初始化项目时使用地址前缀自动匹配。

## What Changes

- 将 Git 凭据 API 注册为仅要求登录身份的个人账号接口。
- 保持服务层按平台与当前用户筛选凭据，用户不能读取或变更其他用户的凭据。
- 增加普通登录用户访问 Git 凭据接口的授权回归测试，并覆盖未登录拒绝和跨用户隔离。
- 在接口文档中明确该模块的认证边界和资源归属规则。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `identity/git-credentials`: Git 凭据管理由菜单权限访问调整为登录用户自助访问，同时保留平台与用户资源隔离。

## Impact

- 后端 API 授权策略注册表及其安全集成测试。
- `identity/git-credentials` OpenSpec 要求与 Git 凭据 API 文档。
- 不改变数据库结构、凭据加密方式、地址前缀匹配规则或会话初始化流程。
