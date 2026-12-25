# Tasks

## 1. 后端密钥复制接口

- [x] 1.1 新增稳定的“主密钥未配置”错误码、当前用户范围的复制服务方法和 `POST /api/v1/account/git-credentials/{id}/secret/copy` 接口，成功响应设置 `Cache-Control: no-store` 且只返回目标主密钥；先补充并运行 Controller/Service/权限测试验证成功、跨用户、未配置密钥、加密主密钥不可用和不读取 Passphrase 场景

## 2. 前端复制交互

- [x] 2.1 在 Git 凭据 API、Pinia store、列表卡片和编辑抽屉中增加复制入口，使用 Clipboard API 直接复制且不回填密钥；按钮具备 loading/disabled、成功提示、失败可重试和未配置隐藏状态；先补充并运行前端单元测试验证请求路径、成功复制、失败恢复和重复点击保护

## 3. 契约与文档

- [x] 3.1 更新 `apis/git-credentials.md`、主 OpenSpec 规格和前端中英文文案，明确复制接口的认证边界、明文响应特殊用途、`no-store`、不复制 Passphrase 和不回显编辑规则；验证文档端点覆盖与 `openspec validate --strict` 通过

## 4. 集成验证

- [x] 4.1 运行相关后端测试、前端测试与类型检查，完成计划一致性、代码规范、后端可靠性、前端交互和敏感信息检查；验证任务分支干净并可合并回 `develop`

## Workflow follow-up

- 通过所有实现与审查门禁后，将变更合并到 `develop`。
- 同步 `identity/git-credentials` 主规格并归档 OpenSpec 变更。
- 完成最终审计，确认没有未完成任务或未验证要求。
