# Tasks

## 1. 路径恢复回归测试

- [x] 1.1 在快速会话个人 Skill 同步测试中覆盖 `_pending/...` 且受控目录存在时使用 `_sessions/<workspaceId>`，验证同步目标路径正确。
- [x] 1.2 在同一测试范围覆盖受控目录缺失或为符号链接时仍返回 `PATH_OUT_OF_BOUND`，验证不会调用 Skill Runtime 对账。

## 2. 最小后端修复

- [x] 2.1 实现仅针对 `_pending/...` 的受控目录恢复，并保持任意不受管路径和符号链接拒绝；验证快速会话个人 Skill 同步相关测试通过。
- [x] 2.2 运行后端完整编译、相关服务测试和 OpenSpec 严格校验，确认现有 API 响应与版本短写流程未回归。

## Workflow follow-up

- 通过代码审查、计划一致性审计和最终验证后，将本任务合并回 `develop`。
- 归档 OpenSpec change，并恢复原 checkout 中用户预存的前端改动。
