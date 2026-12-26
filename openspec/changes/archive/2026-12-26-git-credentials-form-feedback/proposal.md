# Proposal

## Why

Git 凭据页面当前存在两个阻塞用户操作的问题：Git 提交身份字段的嵌套表单状态不是深度响应式，导致用户输入不稳定；地址前缀校验失败时只显示笼统的“参数无效”，用户无法知道正确格式。当前页面也没有持续可见的地址示例，用户容易遗漏 HTTPS 主机地址末尾的 `/`。

## What Changes

- 修复 Git name 和 Git email 字段的响应式表单状态，确保输入、校验和提交保持一致。
- 为 Git 地址前缀提供持续可见的格式示例和格式说明。
- 将地址前缀校验失败映射为字段级错误，指出错误字段和可修复格式。
- 让 HTTPS 主机级地址前缀规范化为带 `/` 的 canonical 地址，避免合法意图因末尾斜杠缺失被拒绝。
- 增加前端表单和后端地址解析回归测试。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `identity/git-credentials`: 修改凭据创建表单的输入响应性、地址格式反馈和 HTTPS 地址前缀规范化行为。

## Impact

- 前端：Git 凭据页面、Git 凭据表单、中文和英文文案、相关 Vitest 测试。
- 后端：Git 地址解析与凭据校验、相关 JUnit 测试。
- API 路径和请求字段保持不变；仅放宽并规范化不带路径的 HTTPS 主机前缀，错误响应继续使用稳定的 `GIT_CREDENTIAL_INVALID` 错误码并保留字段详情。
