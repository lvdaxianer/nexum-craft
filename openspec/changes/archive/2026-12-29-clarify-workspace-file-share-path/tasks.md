# Tasks

## 1. Runtime 路径契约

- [x] 1.1 补充 `publish_workspace_file_preview` 的 Tool schema 描述，明确当前会话工作区根目录、正确/错误路径示例、文件与目录边界，并用 Runtime 单元测试验证定义内容
- [x] 1.2 保持 Tool 提交规范化工作区相对路径，覆盖 `artifacts/a.md` 等任意文件类型的请求体测试，并验证不会拼接物理路径或 session ID

## 2. 会话工作区持久化

- [x] 2.1 在快速会话 Runtime provision 成功后持久化真实工作区路径，并兼容恢复可验证的历史 `_pending` 会话；新增服务测试验证保存顺序和受控目录恢复
- [x] 2.2 为工作区根目录不可用增加稳定错误码，并为根目录不存在、目录输入、越界路径分别补充快照服务测试

## 3. 验证与交付

- [x] 3.1 运行 Runtime 定向测试、Backend 文章分享和会话服务测试、类型检查与 `git diff --check`
- [x] 3.2 完成 OpenSpec 校验、代码审查和任务审计，确认现有用户改动未被覆盖后提交并合并到 `develop`

## Workflow follow-up

- Archive the change after the implementation and integration audit are complete.
