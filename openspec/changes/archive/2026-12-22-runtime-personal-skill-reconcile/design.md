# Design

## Context

当前平台会在会话进入前计算个人 Skill 指纹，并把物化后的 Skill 目录交给 Runtime。现有网关将整个个人集合包装成 `{source, skills}` 后发送集合级 `PUT`，但 `nexum-ai@1.0.2` 的 Session Skill 路由只接受集合级 `POST` 添加和按名称 `DELETE` 停用。Runtime 返回的 Session Skill 摘要不包含本地路径或平台来源标记，因此平台不能通过 Runtime 查询结果安全地推断哪些条目属于个人 Skill。

## Goals / Non-Goals

**Goals:**

- 使用当前 Runtime 已实现的 HTTP 方法和请求体完成个人 Skill 同步。
- 持久化上一轮成功同步的个人 Skill 名称，只对账和停用平台自己管理的过期项。
- 保持指纹短路、悲观锁、失败可重试和模板目录隔离语义。
- 让空个人 Skill 集合可以清理上一轮个人 Skill。

**Non-Goals:**

- 不修改 Runtime 服务或升级 `nexum-ai` 版本。
- 不改变平台公开同步接口的 URL、请求参数或响应结构。
- 不把个人 Skill 注册到 Runtime Global Registry。

## Decisions

### 1. 使用名称快照作为平台管理边界

在 `conversation_sessions` 增加个人 Skill 名称快照。同步时，旧快照减去当前名称集合的部分通过 Runtime `DELETE /session/{id}/skills/{name}` 停用；当前集合通过现有批量 `POST /session/{id}/skills` 添加。只使用旧快照做清理，不遍历 Runtime 的所有 Session Skill，避免误操作项目模板或其他来源。

备选方案是依赖 Runtime 返回本地路径或增加 Runtime 专用来源字段，但当前协议没有这些字段，且需要升级外部服务；名称快照是在现有协议下可回滚、可重试的最小变更。

### 2. 将 Runtime 操作集中在 Skill Gateway

`PersonalSkillSessionSyncService` 只负责计算当前/上一轮集合并调用一个对账方法；HTTP 方法、路径编码、请求体格式和稳定错误映射继续由 `HttpNexumSkillGateway` 负责。网关先停用过期名称，再用 Runtime 支持的数组请求体添加当前集合。

### 3. 成功确认点保持在所有外部步骤之后

只有 Runtime 对账和本地旧目录清理完成后，才保存个人 Skill 指纹与名称快照。任何一步失败都不确认新状态；重试会再次使用旧快照和当前目录集合完成收敛。对账不是 Runtime 原子操作，因此中途失败允许重复 POST/DELETE，接口必须保持幂等。

## Risks / Trade-offs

- [Runtime 对账由多个请求组成] → 失败时保留旧指纹和名称快照，下一次请求重新对账；重复 POST/DELETE 使用 Runtime 的幂等语义。
- [历史会话没有名称快照] → 迁移将该字段置空；新实现不会猜测或删除未知的 Runtime Skill，首次成功同步后建立可管理快照。
- [不同来源使用相同 Skill 名称] → 平台只停用自己上一轮记录的过期名称；当前集合使用同名 POST 更新/启用，避免扫描并删除模板集合。

## Migration Plan

1. 发布数据库迁移，增加带空字符串默认值的个人 Skill 名称快照字段。
2. 发布后端网关和同步服务；旧会话可正常进入，指纹变化时建立名称快照。
3. 若需要回滚，回滚应用代码并保留新增列；旧代码忽略该列，数据库回滚在确认没有新版本实例运行后执行。
