# Proposal

## Why

当前 Skill 批量上传会把 ZIP 根目录的普通文件视为非法布局。实际批量包可能带有 `MANIFEST.md`、`README.md` 等说明文件，但真正的 Skill 都位于各自的顶层目录中，因此合法的多 Skill 包会被错误拒绝。

## What Changes

- 多 Skill ZIP 只按顶层文件夹拆分 Skill，每个顶层文件夹仍必须直接包含 `SKILL.md`。
- 忽略 ZIP 根目录的普通文件，不将其加入任何 Skill 的内容，也不因其存在拒绝上传。
- 保留 ZIP 路径安全、条目数、压缩大小和解压大小限制；不安全路径仍然拒绝。
- 同步更新上传提示、API 文档和 Skill marketplace 规格场景。

## Impact

- 后端 `SkillPackageValidator` 的 ZIP 布局解析和批量拆包。
- Skill 上传弹窗提示、Skill marketplace REST API 文档和规格。
- 不改变审核、存储、同名替换和批量失败回滚规则。
