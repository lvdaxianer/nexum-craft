# Proposal

## Why

用户重新进入带有个人 Skill 的会话时，服务端在持有会话悲观锁和数据库事务的同时调用 Runtime。POC 使用单连接池时，Runtime 的阻塞请求会占住唯一数据库连接，随后会话列表请求只能等待，最终在前端 10 秒超时；页面表现为“正在同步个人 Skill”或会话列表加载失败。

现有 fingerprint 只能在同步时重新读取个人库并计算，不能表达“同一个用户的 Skill 集合自上次同步后是否变化”，也无法让会话在版本未变化时快速跳过 Runtime。需要把用户级 Skill 版本作为明确的同步事实，并将外部 Runtime 调用从数据库事务中移出。

## What Changes

- 新增按 `platform + user` 维度维护的个人 Skill 版本；个人 Skill 上传、加入、移除和实际当前版本变更成功后递增版本。
- 快速会话和项目工作区会话保存最近一次成功同步的个人 Skill 版本。
- 进入会话时先读取用户版本和会话版本：版本相同直接返回，不访问 Runtime；版本不同时才构造同步快照并执行 Runtime 对账。
- 将同步拆为“短读事务 → 事务外文件/Runtime 操作 → 短写事务”三段；Runtime 阻塞期间不持有会话数据库锁，写入前再次校验用户版本，防止旧同步结果覆盖新 Skill 版本。
- 保留 fingerprint 和名称快照作为 Runtime 对账的兼容事实，但版本比较成为是否需要同步的首要条件。
- 同步响应返回已确认的用户 Skill 版本；前端沿用 pending/error/retry 生命周期，不因同步等待阻塞会话列表，版本未变化时立即进入聊天。
- 为 Runtime HTTP 调用设置连接、响应和总时限，并让超时失败保持可重试，不伪造会话已同步。

## Capabilities

### Modified Capabilities

- `platform/personal-skill-library`: 定义按用户维护的单调 Skill 版本及其变更入口。
- `platform/nexum-runtime-bridge`: 使用用户版本保护个人 Skill 同步，并拆分外部调用与数据库事务。
- `platform/quick-session-mode`: 会话重进按版本短路，列表与聊天保持可恢复，失败可重试。

## Impact

- 后端个人 Skill 领域、Flyway 迁移、快速会话/工作区会话同步服务、Runtime HTTP 网关和响应 DTO。
- 前端快速会话同步 API、状态 store 与页面状态测试。
- `apis/session-management.md` 需要记录版本字段、短路语义和可重试错误行为。
- 现有 fingerprint 字段和名称快照保留，用于兼容已有数据；新增版本迁移为历史用户初始化为可比较的默认版本。
