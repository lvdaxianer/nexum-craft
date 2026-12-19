# Tasks

## 1. ZIP 解析

- [x] 1.1 添加根目录普通文件被忽略的失败用例，覆盖多目录和单目录 ZIP。
- [x] 1.2 修改 `SkillPackageValidator`，忽略根目录普通文件并保留路径安全校验。
- [x] 1.3 用真实批量 ZIP 验证 27 个 Skill 文件夹均可拆出，根目录 `MANIFEST.md` 不进入任何包。

## 2. 契约与交互

- [x] 2.1 更新上传弹窗提示和 Skill marketplace API 文档。
- [x] 2.2 更新 `platform/skill-marketplace` 规格，明确根目录文件忽略行为。

## 3. 验证

- [x] 3.1 运行 Skill 相关后端测试、全量后端测试、前端测试和 OpenSpec 校验。
- [x] 3.2 完成代码审查、工作树审计和提交/合并收口。
