# Spec Delta

## ADDED Requirements

### Requirement: Runtime-bound persistence identifiers are UUID strings

系统 SHALL 使用 UUID 字符串标识会话绑定、项目初始化记录、交付轮次、交付物、执行记录和幂等记录的内部主键及外键；Nexum 会话 ID 仍按 Runtime 协议保存为外部字符串。

#### Scenario: Session binding survives Runtime restart

- **WHEN** 平台创建会话绑定并重启 Runtime 或 Spring Boot
- **THEN** 系统使用同一 UUID 绑定记录和同一外部 session ID 恢复会话，不产生重复绑定

#### Scenario: Delivery records keep UUID relations

- **WHEN** 用户创建 Delivery Round 并生成阶段产物或执行记录
- **THEN** 轮次、材料、产物、前序产物和执行记录之间的 UUID 外键关系保持可查询且唯一

#### Scenario: Persistence migration preserves recovery state

- **WHEN** 对已有平台数据库执行 UUID 迁移
- **THEN** 幂等记录、项目初始化检查点、事件序号和模型快照内容不变，仅内部资源标识及其引用类型改变
