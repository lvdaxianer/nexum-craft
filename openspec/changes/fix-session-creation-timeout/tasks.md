# Tasks

## 1. Runtime 自动插件修复

- [x] 1.1 增加 `token-usage` 自动插件契约测试，并确认修复前测试失败。
- [x] 1.2 将 `token-usage` 纳入 Runtime 自动激活列表。
- [x] 1.3 在目标物理机重新构建并部署 Runtime bundle，补齐插件文件和 Usage Sink 配置。
- [x] 1.4 通过 Runtime 激活接口、Backend 健康检查和浏览器创建会话验证。

## 2. 文档和审计

- [x] 2.1 将本次超时根因和部署检查项写入物理机部署手册。
- [x] 2.2 完成 focused tests、代码评审、实现一致性审计和 per-task audit。

## Workflow follow-up

- 集成分支：`develop`
- 任务分支：`fixes/✅BUG-001-T1--修复会话创建超时`
- 当前变更修复已有行为，不引入新的业务 capability，因此使用 `skip_specs: true`。
