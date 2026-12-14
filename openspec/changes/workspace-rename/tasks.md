# Tasks

## 1. 后端重命名接口

- [x] 1.1 以失败测试定义 `PATCH /api/v1/workspaces/{id}/name` 的成功、空名称、重复名称和不可访问工作区行为，实现请求模型、领域重命名、项目内排除自身的冲突校验、Controller/Service/Repository 链路，并更新 `apis/workspace-management.md` 的完整端点契约；验证后端工作区 Controller 测试通过且文档覆盖新增路由

## 2. 前端数据链路

- [ ] 2.1 以失败测试定义工作区重命名 API 与 store 按 ID 合并成功响应、保留错误状态的行为，并接入真实 API、Pinia action 和 Mock handler；验证 API/store/Mock 测试通过

## 3. 前端交互

- [ ] 3.1 以失败测试定义工作区右键菜单的“重命名”入口和弹窗提交行为，并实现输入校验、加载禁用、失败保留输入重试、成功关闭和键盘退出；验证组件与会话工作台测试通过
- [ ] 3.2 完成跨页面名称响应式同步与全量回归验证，确认项目抽屉、会话标签和当前会话标题都按工作区 ID 更新且既有克隆流程无回归；验证前端 typecheck、unit、build 与后端相关测试通过

## Workflow follow-up

- 完成每项任务的计划一致性、代码规范、领域可靠性、交互和 per-task audit 后再勾选。
- 全部任务完成后执行最终审计并归档 OpenSpec change。
