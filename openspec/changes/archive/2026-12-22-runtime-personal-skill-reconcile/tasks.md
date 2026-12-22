# Tasks

## 1. Runtime 对账契约

- [x] 1.1 为 Session 个人 Skill 名称快照增加数据库迁移和实体读写能力，并用迁移检查验证现有会话可升级
- [x] 1.2 先写失败测试，验证个人 Skill 网关使用 Runtime 支持的 `DELETE` 清理过期名称和数组 `POST` 添加当前 Skill；再实现网关对账逻辑并通过网关定向测试

## 2. Session 同步流程

- [x] 2.1 先写失败测试，验证同步服务传递上一轮名称快照、保存当前名称快照，并在 Runtime 失败时不保存新状态；再实现同步服务改造并通过服务定向测试
- [x] 2.2 更新 `apis/session-management.md`，准确描述个人 Skill 同步的对账语义、失败响应和重试行为，并验证 Controller 路由覆盖仍完整

## 3. 验证与审计

- [x] 3.1 运行后端相关测试、OpenSpec 严格校验和必要的编译验证，确认不回归模板 Skill 注册路径
- [x] 3.2 完成代码审查、计划一致性审计和工作区状态审计，确认任务分支只包含本次修复内容

## Workflow follow-up

- 通过 OpenSpec verify change 检查实现与规范一致后归档变更。
