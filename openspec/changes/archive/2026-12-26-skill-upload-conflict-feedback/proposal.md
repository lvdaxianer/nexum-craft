# Proposal

## Why

当前 Skill 资源把公共 Skill 和个人 Skill 放在同一个平台级名称唯一空间，导致用户已有个人 Skill 时无法上传同名公共/全局 Skill。公共 Skill 是更高优先级的能力来源，必须允许它与个人 Skill 同名并独立进入审核、启用和全局引用流程。

## What Changes

- 将公共 Skill 与个人 Skill 的名称唯一性拆分为不同作用域。
- 公共上传只查找同平台公共资源并沿用公共资源的版本替换规则；个人上传只查找当前用户的个人资源。
- 为公共和个人名称作用域增加数据库唯一性迁移与持久化测试。
- 保持已有公共上传、个人上传、审核和 Runtime Global 接口结构不变。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `platform/skill-marketplace`: 同名公共 Skill 与个人 Skill 可以共存，公共/全局 Skill 优先于个人 Skill 的名称冲突规则。

## Impact

- 后端 Skill 资源仓储、上传服务和数据库唯一索引。
- 不新增接口，不改变上传成功响应或审核状态机；前端无需为该场景显示错误。
