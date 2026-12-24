# Design

## Context

上传解析已经能识别 `A/SKILL.md`、`B/SKILL.md` 这类多目录包，但 `SkillPackageValidator` 额外把所有根目录文件标记为非法。根目录文件与任一 Skill 没有归属关系，因此不应参与目录包校验或被复制到拆出的 Skill ZIP。

## Decisions

1. **根目录普通文件不参与布局判断**：扫描时仍先执行路径安全校验和重复条目校验，但不再把合法的根目录普通文件记为 `hasRootFile`。
2. **Skill 目录规则不变**：每个识别出的顶层目录必须包含直接子路径 `<目录>/SKILL.md`；缺失时仍整体拒绝批次。
3. **扁平包兼容保留**：根目录 `SKILL.md` 仍作为历史单 Skill 包格式处理，其他根目录文件不会进入扁平 Skill 内容。
4. **安全限制不放宽**：根目录的 `../`、绝对路径、反斜杠、重复条目等仍在忽略文件之前被拒绝。

## Verification

- 使用单元测试覆盖多目录包和单目录包带 `MANIFEST.md` 的情况，并断言根文件不在 Skill entries 中。
- 使用提供的 `nexum-development-workflow-skills.zip` 做实际解析回归，确认生成 27 个 Skill 且不包含 `MANIFEST.md`。
- 运行后端 Skill 相关测试、全量后端测试和前端测试。
