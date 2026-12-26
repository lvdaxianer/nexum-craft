# Tasks

## 1. Git 凭据表单交互与地址规范化

- [x] 1.1 先为 Git name/email 深度响应式输入、地址字段持续示例与字段级错误映射、HTTPS 主机前缀规范化分别补充回归测试并确认测试按预期失败；再实现前端表单状态和错误反馈、中文/英文文案、后端地址解析调整，最后运行前端相关 Vitest/TypeScript 检查与后端 Git 凭据测试验证全部需求。

## Workflow follow-up

- 运行 `openspec validate git-credentials-form-feedback --strict` 并完成实现一致性审计。
- 通过代码审查、前端交互审查、后端可靠性审查和最终验证后标记任务完成并提交。
- 合并任务分支到 `develop`，归档 OpenSpec change，并验证集成分支包含全部变更。
