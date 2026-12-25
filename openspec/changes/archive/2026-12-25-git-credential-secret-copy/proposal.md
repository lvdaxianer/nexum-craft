# Proposal

## Why

用户已经可以为自己的 Git 地址配置加密凭据，但编辑页面不会回显已保存密钥，导致用户无法直接取回并复制自己的 Token 或 SSH 私钥。需要增加一个明确的“复制密钥”动作，同时保持列表、编辑回填和普通 API 响应不泄露敏感明文。

## What Changes

- 为当前登录用户增加按凭据 ID复制已保存主密钥的独立接口。
- 复制接口只允许访问当前平台和当前用户拥有的凭据，其他用户凭据不返回内容。
- 前端在凭据列表和编辑界面提供复制动作，直接写入系统剪贴板，不把密钥填入表单或持久化到浏览器。
- 新增凭据时 Token/SSH 私钥继续必填；编辑时密钥不回显，留空保留原值，输入新值替换旧值。
- 更新 Git 凭据 API 文档、前后端测试和脱敏规则说明。

## Capabilities

### New Capabilities

- None.

### Modified Capabilities

- `identity/git-credentials`: 允许当前用户通过显式复制动作取回自己已保存的主密钥；普通列表、创建、编辑和日志仍不得包含敏感明文。

## Impact

- Backend Git credential controller/service/API error handling and tests.
- Frontend Git credentials list, edit drawer, API client, store, translations and tests.
- `apis/git-credentials.md` and the main identity Git credentials specification.
- No database schema or dependency change is required.
