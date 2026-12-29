# Design

## Context

平台已有工作区 Session 缺失恢复流程，但 `HttpNexumSessionGateway` 只按 HTTP 404 和 `NEXUM_SESSION_NOT_FOUND` 识别缺失。实测旧版 `nexum-ai@1.3.4` 对不存在 Session 的 PUT 更新返回 `500 NEXUM_SESSION_UPDATE_FAILED`，而存在 Session 的相同更新返回 200。Runtime 包声明和锁文件已是 1.3.5，但本地安装产物可能滞后，因此协议边界必须兼容已部署的旧版本，并通过安装校验消除漂移。

## Goals / Non-Goals

**Goals:**

- 让旧版和新版 Runtime 的“绑定会话不存在”响应都进入既有恢复流程。
- 保持普通更新失败不会误创建替代 Session。
- 用测试固定响应分类、并发恢复和失败清理行为。
- 让 Runtime 实际安装版本与 lock 文件一致，并记录可重复的验证命令。

**Non-Goals:**

- 不修改浏览器 API、平台错误码或 Session 绑定数据模型。
- 不通过直接删除平台绑定或手工修改数据库绕过恢复流程。
- 不把所有 Runtime 500 都解释为会话缺失。

## Decisions

### 1. 在 Gateway 边界做版本兼容分类

扩展 Runtime 响应分类器：新版只接受 `404 + NEXUM_SESSION_NOT_FOUND`；旧版仅在工作区绑定 Session 的 PUT 更新路径上接受 `500 + NEXUM_SESSION_UPDATE_FAILED`。其它状态和错误码继续按 Runtime 不可用处理。这样兼容逻辑集中在协议边界，不污染 SessionBindingService 的恢复编排。

备选方案是强制先升级所有 Runtime 再修后端。该方案不能覆盖已经运行的旧实例，且升级窗口内仍会失败，因此不作为唯一方案。

### 2. 复用现有恢复、CAS 和补偿路径

缺失分类仍抛出 `NexumSessionMissingException`，由已有的替代 Session 创建、条件替换、并发败者清理和异常补偿负责一致性。避免新增第二套恢复状态机。

### 3. 依赖安装以 lock 文件为唯一来源

运行前对 `nexum-runtime` 执行 `npm ci`，并用 `npm ls nexum-ai` 验证解析结果为 1.3.5；不提交 `node_modules`。README 与启动检查只记录可重复的安装/验证方式，不把本机安装产物当作源码变更。

### 4. 日志保持受控

保留现有请求审计和 Runtime 失败日志；测试和诊断不得记录 token、模型凭据或完整请求/响应正文。协议分类使用已有 traceId 关联，默认不增加高频 INFO 日志。

## Risks / Trade-offs

- [风险] 旧版错误码 `NEXUM_SESSION_UPDATE_FAILED` 可能覆盖少量其它更新失败 → 仅在受控 Session PUT 路径且错误码匹配时触发恢复，并覆盖正常更新失败回归测试。
- [风险] 依赖重装会暴露 Runtime 1.3.5 的其它协议差异 → 先通过 Runtime 测试、类型检查和真实恢复验收，再允许回滚到原安装产物；源码声明保持与 lock 文件一致。
- [风险] 恢复请求可能并发到达 → 继续使用平台绑定的条件更新和替代 Session 清理机制，并验证重复重试不会留下多个有效绑定。

## Migration Plan

1. 在修复分支先添加响应分类测试和恢复回归测试。
2. 实现兼容分类，运行后端 focused test 与 Runtime test/typecheck。
3. 对本地 Runtime 执行 `npm ci`，确认 `npm ls nexum-ai` 为 1.3.5，重启 Runtime 和 Spring。
4. 使用已丢失的工作区 Session 点击“重试恢复”，验证新 Session、平台绑定和页面状态。
5. 若新版本存在独立问题，回滚 Runtime 安装产物并保留后端兼容逻辑；不回滚平台数据库绑定。
