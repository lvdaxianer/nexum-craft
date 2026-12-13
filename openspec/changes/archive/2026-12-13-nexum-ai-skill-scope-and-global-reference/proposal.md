# Proposal

## Why

当前平台仍按旧版 nexum-ai 协议把 Skill 注册为 Global，再通过 Session 启用；最新 Runtime API 已将 Global Skill 和 Session 私有 Skill 明确分离，旧的 `{address}` 注册请求也不再兼容。与此同时，Skill 广场缺少平台管理员将审核通过且已启用 Skill 注册到 Runtime Global Registry 的能力，导致全局能力无法被显式管理。

本次变更统一 Runtime Skill 作用域语义：模板 Skill 使用 Session 私有绑定，Skill 广场的“引用全局”才负责 Global 注册，并在审核、启停、版本和编辑变化时自动解除全局引用。

## What Changes

- **BREAKING** 将 nexum-ai Global Skill 注册请求从旧的 `{address}` 改为最新的 `{name, path}` 协议，并使用 Skill 名称执行注销。
- **BREAKING** 模板 Skill 不再注册为 Runtime Global Skill；创建或恢复项目 Session 时改为使用 Session Skill API 绑定私有 Skill 副本。
- 新增 Skill 广场“引用全局”和“取消全局”能力，只有审核通过、当前版本且已启用的 Skill 才允许引用全局。
- 持久化 Skill 的 Runtime 全局引用状态，并在停用、驳回、编辑/上传新版本、切换当前版本和删除前自动取消全局引用。
- 将 Skill ZIP 从平台对象存储安全解压到 Runtime 可访问目录后再执行 Global 注册。
- 增加 Runtime 不可用、全局引用条件不满足和并发版本冲突的稳定错误处理。
- 更新 Skill 广场前端按钮、状态展示、确认交互、接口文档和自动化测试。

## Capabilities

### New Capabilities

- `platform/skill-global-reference`: 管理平台 Skill 到 nexum-ai Global Registry 的显式引用、取消引用、状态门禁和自动失效。

### Modified Capabilities

- `platform/skill-marketplace`: Skill 响应增加全局引用状态；状态变更必须维护 Runtime Global 一致性。
- `platform/nexum-runtime-bridge`: 适配最新 Global Skill 注册/注销协议，并支持 Session 私有 Skill 批量绑定。
- `platform/scenario-project-creation`: 模板 Skill 从 Runtime Global Registry 改为目标 Session 的私有 Skill 绑定。

## Impact

- 后端 Skill 领域模型、Flyway 迁移、Skill REST Controller、Runtime HTTP Gateway、对象存储解压器和项目 Session 初始化流程。
- 前端 marketplace Skill 类型、API、Pinia store、资源卡片和页面交互。
- `apis/skill-marketplace.md` 及相关 OpenSpec 能力规格。
- Runtime 依赖当前项目中的 `nexum-ai 0.4.0-beta.1` 协议；Runtime 与平台必须共享可访问的 Global Skill 目录。
- 该方案假定一个私有 Runtime 实例服务一个平台范围；若多个平台共享同一个 Runtime，后续需要增加 Global Skill 名称命名空间策略。
