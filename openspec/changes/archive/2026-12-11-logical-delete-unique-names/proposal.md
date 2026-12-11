# Proposal

## Why

逻辑删除后的 Prompt 和场景模板仍被数据库的全量名称唯一约束占用，导致用户重新创建同名资源时收到无上下文的 409 请求冲突。项目虽然已经定义了删除后可复用名称，但数据库没有恢复活动项目的唯一约束，存在并发创建同名活动项目的风险。

## What Changes

- 将 Prompt 和场景模板的名称唯一性收窄到 `deleted=false` 资源。
- 为项目恢复“仅未删除项目名称唯一”的数据库约束，并与现有大小写不敏感服务校验保持一致。
- 保持 Skill 已有的活动名称唯一实现，并补充跨数据库回归测试。
- 保持逻辑删除资源的历史记录、版本、文件和引用不变。

## Capabilities

### New Capabilities

- 无。

### Modified Capabilities

- `platform/prompt-marketplace`: 逻辑删除后的 Prompt 规范化名称可在同平台重新使用。
- `platform/scenario-template-versioning`: 逻辑删除后的场景模板规范化名称可在同平台重新使用。
- `platform/project-archive-lifecycle`: 逻辑删除后的项目名称可复用，同时保持活动项目大小写不敏感唯一。

## Impact

影响后端 Flyway PostgreSQL/H2 迁移、Prompt/场景模板/项目的数据库约束，以及迁移级测试；不修改 HTTP API 形状和前端交互。
