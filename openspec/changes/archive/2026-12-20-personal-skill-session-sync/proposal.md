# Proposal

## Why

当前 Skill 广场上传的 Skill 必须经过审核，用户无法把自己的 Skill 直接作为个人会话能力使用；项目模板 Skill 也不能表达“我的 Skill”集合与会话实际注册版本之间的同步状态。需要在现有 Skill 广场能力上增加个人 Skill 库，同时让会话只在个人 Skill 集合发生变化时同步 Runtime，避免重复注册和旧 Skill 残留。

## What Changes

- 在现有 Skill 广场中增加“我的 Skill”个人库；用户自己上传的 Skill 自动归入个人库，广场 Skill 可以加入或移出个人库。
- 个人上传复用广场现有 ZIP 安全校验、批量目录解析、版本化、对象存储、名称冲突和审计规则，但上传后直接处于可用状态，不进入人工审核。
- 为个人 Skill 集合生成稳定版本指纹，并为每个会话保存最近一次成功同步的指纹。
- 每次进入或恢复会话时比较指纹；一致时跳过 Runtime 注册，不一致时只替换个人来源的 Session Skill，保留项目模板和其他来源 Skill。
- 同步成功后才记录新的会话指纹；Runtime 清理或注册失败时保留旧指纹，允许下次重试。
- 在 Skill 广场和会话入口显示个人 Skill 的同步状态，并为同步失败提供可重试反馈。

## Capabilities

### New Capabilities

- `platform/personal-skill-library`: 定义用户个人 Skill 上传、选择、版本指纹和可用性边界。

### Modified Capabilities

- `platform/skill-marketplace`: 增加个人上传免审核、个人库展示以及广场 Skill 加入/移出个人库的行为。
- `platform/nexum-runtime-bridge`: 增加按来源替换个人 Session Skill 的幂等同步和失败恢复行为。
- `platform/quick-session-mode`: 会话进入或恢复前检查并同步当前用户的个人 Skill 集合。

## Impact

- 后端 Skill 领域、用户 Skill 库持久化、Skill Controller/Service、会话领域和 Runtime Skill Gateway。
- 新增 Flyway 迁移、个人 Skill REST 接口、Session 同步接口及对应 API 文档。
- 前端 Skill 广场、个人 Skill 状态管理、快速会话进入流程和中英文文案。
- Nexum Runtime Session Skill 边界需要支持只替换个人来源 Skill；平台侧通过契约测试确保不会清理项目模板 Skill。
