# Proposal

## Why

Skill 广场引用采用单顶层目录结构的合法 ZIP（例如 `commit/SKILL.md`）时，平台虽然正确保留了 ZIP 结构，但把上级物化目录传给 Runtime。nexum-ai 要求注册 `path` 直接指向包含 `SKILL.md` 的 Skill 源目录，因此引用全局会失败。

## What Changes

- 修正 Global Skill 物化器返回的 Runtime 源目录：扁平包返回物化根目录，单顶层目录包返回顶层 Skill 目录。
- 保留原始 ZIP 的目录结构，不改变对象存储内容和 Session Skill 下发逻辑。
- 增加扁平包、单目录包和 Runtime 可读源目录的回归测试。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `platform/skill-global-reference`: 约束 Global 注册必须传入直接包含 `SKILL.md` 的物化源目录。

## Impact

- 影响 `GlobalSkillSourceProvisioner` 及其单元测试。
- 不改变 Skill 广场 REST 路由、数据库字段、Runtime 注册协议或 ZIP 存储布局。
- 当前运行实例需要重启后加载修复后的后端代码。
