# Design

## Context

Skill 包校验器允许两种合法布局：根目录直接包含 `SKILL.md`，或所有内容位于唯一顶层目录下。当前 Global 物化器只负责解压并返回确定性版本容器目录；这对扁平包成立，但对 `commit/SKILL.md` 包会把 Runtime 源路径指向错误的上级目录。

## Decision

保留物化目录的原始 ZIP 层级，在解压完成后解析 Runtime 源根目录：

1. 如果 `<target>/SKILL.md` 存在，返回 `<target>`。
2. 否则如果 `<target>` 恰好有一个直接子目录且该子目录包含 `SKILL.md`，返回这个子目录。
3. 其他情况返回 `SKILL_PROVISION_FAILED`，避免向 Runtime 传入无法扫描的目录。

解析只发生在物化完成后，临时目录替换和 ZIP Slip 边界校验保持不变。`SkillGlobalReferenceService` 继续使用返回目录调用 `registerGlobal(name, path)`，不改变数据库或 REST 行为。

## Error and Recovery

源根目录解析失败时，删除临时目录并返回现有稳定错误；Runtime 注册失败时，平台保持现有全局引用未成功状态。已经物化的确定性目录可由下次引用覆盖，不删除对象存储 ZIP。

## Testing

- 单元测试验证扁平包返回物化根目录。
- 单元测试验证 `commit/SKILL.md` 返回 `commit` 子目录且文件仍保留在该目录中。
- 单元测试验证不符合两种布局的物化结果被拒绝。
- 运行 Global 引用服务、Runtime 网关和后端全量测试；重启本地 Runtime/Backend 后通过真实 HTTP 验证注册返回 200。
