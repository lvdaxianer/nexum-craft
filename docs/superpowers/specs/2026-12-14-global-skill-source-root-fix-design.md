# 全局 Skill 源目录路径修复设计

## 结论

保留合法 Skill ZIP 的原始结构（包括 `commit/SKILL.md`），只在注册 Runtime 时把路径解析到直接包含 `SKILL.md` 的目录。这样不影响上传文件、对象存储、Session Skill，也符合 nexum-ai 的本地源目录契约。

## 现状与问题

`GlobalSkillSourceProvisioner` 将 ZIP 解压到 `.../v1/` 并把该目录返回给 Runtime。扁平 ZIP 可以直接工作；对于 `commit/SKILL.md`，`.../v1/` 不包含 `SKILL.md`，Runtime 返回 `NEXUM_SKILL_REGISTER_FAILED`。

## 方案

- `<target>/SKILL.md` 存在：Runtime path 使用 `<target>`。
- 否则唯一直接子目录 `<target>/<name>/SKILL.md` 存在：Runtime path 使用 `<target>/<name>`。
- 其余布局拒绝，保留既有错误码和清理逻辑。

## 验证

单元测试覆盖两种合法布局和非法布局；本地真实 Runtime HTTP 验证注册请求的 `path` 可被扫描，并确认平台引用流程成功。
